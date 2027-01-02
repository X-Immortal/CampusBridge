package com.campusbridge.integration;

import com.campusbridge.common.error.ErrorCode;
import com.campusbridge.common.web.ApiResponse;
import com.campusbridge.common.web.ErrorResponse;
import com.campusbridge.community.dto.request.UpdatePostRequest;
import com.campusbridge.community.dto.view.ReplyView;
import com.campusbridge.community.enums.ReplyStatus;
import com.campusbridge.discovery.dto.view.TaskDetailView;
import com.campusbridge.discovery.dto.view.TaskListItemView;
import com.campusbridge.discovery.dto.view.TaskReputation;
import com.campusbridge.governance.dto.request.PunishReportRequest;
import com.campusbridge.task.dto.view.TaskDraftView;
import com.campusbridge.task.dto.view.TaskRecordView;
import com.campusbridge.task.dto.view.TaskView;
import com.campusbridge.task.entity.Task;
import com.campusbridge.task.entity.TaskDraft;
import com.campusbridge.task.enums.TaskRole;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.swagger.v3.core.util.Yaml31;
import jakarta.validation.Validator;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static com.campusbridge.support.TestIds.uid;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc(addFilters = false)
@ActiveProfiles("test")
@EnabledIfSystemProperty(named = "exportOpenApi", matches = "true")
class OpenApiExportTest {
    private static final Path CONTRACT = Path.of(System.getProperty("openApiPath", "../docs/openapi.yaml"));

    @Autowired private MockMvc mvc;
    @Autowired private ObjectMapper json;
    @Autowired private Validator validator;

    @Test
    void exportMatchesTheRunningContract() throws Exception {
        byte[] liveJson = load("/v3/api-docs");
        byte[] liveYaml = load("/v3/api-docs.yaml");
        JsonNode contract = json.readTree(liveJson);
        assertEquals(contract, Yaml31.mapper().readTree(liveYaml));
        assertEquals("/api/v1", contract.at("/servers/0/url").asText());
        assertFalse(contract.path("paths").propertyStream()
                .anyMatch(entry -> entry.getKey().startsWith("/api/v1/")));
        var schemas = contract.at("/components/schemas");
        assertNullableEnums(schemas);
        assertJsonResponses(schemas);
        assertViewFields(schemas);
        assertTaskVisibility(schemas);
        assertUploadErrors(contract);
        for (var operation : java.util.List.of("~1posts/post", "~1posts~1{postId}/put",
                "~1tasks~1{taskId}~1completion/post", "~1tasks~1{taskId}~1disputes/post",
                "~1disputes~1{id}~1evidence~1images/post", "~1conversations~1{conversationId}~1messages/post")) {
            var files = contract.at("/paths/" + operation
                    + "/requestBody/content/multipart~1form-data/schema/properties/files");
            assertEquals(9, files.path("maxItems").asInt(), operation);
            int min = operation.contains("evidence") || operation.contains("messages") ? 1 : 0;
            assertEquals(min, files.path("minItems").asInt(), operation);
        }
        var account = contract.at("/components/schemas/PointAccountView/properties");
        assertTrue(account.has("recentCheckInDates"));
        assertFalse(account.has("streakDays"));
        for (var operation : List.of("~1task-drafts~1{draftId}/put", "~1task-drafts~1{draftId}/delete",
                "~1task-drafts~1{draftId}~1publish/post")) {
            var endpoint = contract.at("/paths/" + operation);
            assertTrue(endpoint.path("responses").has("409"), operation);
            assertTrue(endpoint.path("parameters").valueStream().anyMatch(param ->
                    param.path("name").asText().equals("draftVersion") && param.path("required").asBoolean()));
        }
        for (String view : List.of("MessageView", "ConversationView", "TaskView", "PostView")) {
            assertEquals("uuid", schemas.path(view).at("/properties/id/format").asText(), view);
        }
        assertEquals("integer", schemas.at("/MessageView/properties/sequence/type").asText());
        assertEquals("integer", schemas.at("/ConversationView/properties/lastReadSequence/type").asText());
        assertNewSuccessResponses(contract);
        assertSuccessMediaTypes(contract);
        assertTokenAuthContract(contract);
        assertRegistrationContract(contract);
        assertPasswordResetContract(contract);
        assertAccountValidation(schemas);
        assertRequestFields(schemas);
        assertCommunityAndAccountContract(contract);
        assertTrue(contract.at("/components/schemas/TaskDetailView/properties").has("termsVersion"));
        assertTrue(contract.at("/components/schemas/TaskDetailView/properties").has("submissions"));
        assertFalse(contract.path("paths").has("/users/me/credit-history"));
        assertTrue(contract.at("/components/schemas/TaskDisputeView/properties").has("taskStatus"));
        for (String path : List.of("/tasks/{taskId}", "/tasks/{taskId}/accept", "/tasks/{taskId}/applications",
                "/tasks/{taskId}/applications/{applicationId}/accept")) {
            String method = path.equals("/tasks/{taskId}") ? "put" : "post";
            var responses = contract.path("paths").path(path).path(method).path("responses");
            assertEquals("资源状态冲突", responses.at("/409/description").asText(), path);
        }

        if (Boolean.getBoolean("updateOpenApi")) {
            Files.write(CONTRACT, liveYaml);
        }
        assertArrayEquals(Files.readAllBytes(CONTRACT), liveYaml,
                "Run OpenApiExportTest with -DupdateOpenApi=true to regenerate docs/openapi.yaml");
    }

    private static void assertNullableEnums(JsonNode schemas) {
        for (var schema : schemas) {
            for (var field : schema.path("properties")) {
                if (field.has("enum") && strings(field.path("type")).contains("null")) {
                    assertTrue(field.path("enum").valueStream().anyMatch(JsonNode::isNull),
                            () -> "内联枚举排除了 null，请使用 @Schema(enumAsRef = true) " + field);
                }
            }
        }
    }

    private void assertJsonResponses(JsonNode schemas) {
        var success = json.valueToTree(ApiResponse.success());
        var error = json.valueToTree(ErrorResponse.of(ErrorCode.VALIDATION_FAILED, "参数错误", null));
        schemas.propertyStream().forEach(entry -> {
            String name = entry.getKey();
            var schema = entry.getValue();
            if (name.startsWith("ApiResponse")) {
                assertRequiredKeys(schema, success, name);
                assertEquals(List.of("SUCCESS"), strings(schema.at("/properties/code/enum")), name);
                assertFalse(schema.at("/properties/data").isEmpty(), name);
            } else if (name.startsWith("PagedResult")) {
                assertEquals(List.of("items", "page", "size", "total"), strings(schema.path("required")), name);
            }
        });
        assertTrue(success.path("data").isNull());
        assertEquals("null", schemas.at("/ApiResponseVoid/properties/data/type").asText());
        assertRequiredKeys(schemas.path("ErrorResponse"), error, "ErrorResponse");
        assertRequiredKeys(schemas.path("ResponseMeta"), error.path("meta"), "ResponseMeta");
        assertEquals(List.of("field", "message"), strings(schemas.at("/ValidationError/required")));
        assertEquals(List.of("string", "null"), strings(schemas.at("/ValidationError/properties/field/type")));
    }

    private void assertViewFields(JsonNode schemas) {
        var draft = new TaskDraft();
        draft.setId(uid(1));
        draft.setRequesterId(uid(2));
        draft.setRequiresProof(false);
        draft.setCreatedAt(LocalDateTime.now());
        draft.setUpdatedAt(draft.getCreatedAt());
        var view = json.valueToTree(TaskDraftView.from(draft));
        assertRequiredKeys(schemas.path("TaskDraftView"), view, "TaskDraftView");
        assertTrue(view.path("title").isNull());
        var fields = schemas.at("/TaskDraftView/properties");
        assertEquals(List.of("string", "null"), strings(fields.at("/title/type")));
        assertEquals(List.of("string", "null"), strings(fields.at("/deadline/type")));
        assertEquals("date-time", fields.at("/deadline/format").asText());
        assertEquals("boolean", fields.at("/requiresProof/type").asText());
        assertEquals("#/components/schemas/TaskCategory", fields.at("/category/oneOf/0/$ref").asText());
        assertEquals("null", fields.at("/category/oneOf/1/type").asText());
        assertTrue(strings(schemas.at("/TaskCategory/enum")).contains("ERRAND"));

        var reply = new ReplyView(uid(1), uid(2), uid(3), null, null, "回复", ReplyStatus.PUBLISHED, 0,
                LocalDateTime.now(), "作者", null, null, false);
        assertRequiredKeys(schemas.path("ReplyView"), json.valueToTree(reply), "ReplyView");
        assertEquals("string", schemas.at("/ReplyView/properties/parentContentPreview/type").asText());
        assertFalse(strings(schemas.at("/ContentItemView/required")).contains("category"));
        assertEquals("string", schemas.at("/ContentItemView/properties/category/type").asText());

        var dispute = schemas.path("TaskDisputeView");
        var summary = List.of("initiatorId", "initiatorRole", "reason");
        assertTrue(strings(dispute.path("required")).containsAll(summary));
        assertEquals(List.of("string", "null"), strings(dispute.at("/properties/initiatorId/type")));
        assertEquals("null", dispute.at("/properties/initiatorRole/oneOf/1/type").asText());
        assertEquals(List.of("string", "null"), strings(dispute.at("/properties/reason/type")));
    }

    private void assertTaskVisibility(JsonNode schemas) {
        var task = new TaskListItemView(TaskView.from(new Task()), new TaskReputation(uid(1), false, 0, 0, 0), null);
        var guest = json.valueToTree(new TaskDetailView(task, null, null));
        var record = new TaskRecordView(List.of(), List.of(), List.of(), null, null, null, null);
        var owner = json.valueToTree(new TaskDetailView(task, TaskRole.REQUESTER, record));
        var detail = schemas.path("TaskDetailView");
        assertRequiredKeys(detail, guest, "TaskDetailView");
        assertEquals(keys(owner), keys(detail.path("properties")));
        assertFalse(guest.has("history"));
        assertTrue(guest.path("myRole").isNull());
        assertTrue(owner.path("history").isArray());
        assertTrue(owner.path("dispute").isNull());
        assertEquals("array", detail.at("/properties/history/type").asText());
        assertEquals("null", detail.at("/properties/dispute/oneOf/1/type").asText());
        assertEquals("null", detail.at("/properties/providerReputation/oneOf/1/type").asText());
        assertEquals(List.of("string", "null"), strings(detail.at("/properties/providerId/type")));
    }

    private static void assertRequiredKeys(JsonNode schema, JsonNode sample, String name) {
        assertEquals(keys(sample), strings(schema.path("required")).stream().sorted().toList(), name);
    }

    private static List<String> keys(JsonNode object) {
        return object.propertyStream().map(Map.Entry::getKey).sorted().toList();
    }

    private static List<String> strings(JsonNode array) {
        return array.valueStream().map(JsonNode::asText).toList();
    }

    private void assertUploadErrors(JsonNode contract) {
        int multipartOperations = 0;
        for (JsonNode path : contract.path("paths")) {
            for (JsonNode operation : path) {
                if (operation.at("/requestBody/content").has("multipart/form-data")) {
                    multipartOperations++;
                    assertEquals("#/components/schemas/ErrorResponse",
                            operation.at("/responses/413/content/application~1json/schema/$ref").asText(),
                            operation.path("operationId").asText());
                }
            }
        }
        assertTrue(multipartOperations > 0);
        assertFalse(contract.at("/paths/~1verifications/post/responses").has("502"));
    }

    private void assertNewSuccessResponses(JsonNode contract) {
        List<String> reads = List.of("/task-drafts", "/task-drafts/{draftId}", "/tasks/{taskId}/reviews",
                "/users/me/tasks/pending", "/users/me/tasks/pending-count", "/admin/posts/{id}",
                "/admin/posts/{id}/replies");
        for (String path : reads) {
            assertSuccessSchema(contract, path, "get", "200");
        }
        assertSuccessSchema(contract, "/task-drafts", "post", "201");
        assertSuccessSchema(contract, "/task-drafts/{draftId}", "put", "200");
        assertSuccessSchema(contract, "/task-drafts/{draftId}/publish", "post", "200");
        assertTrue(contract.path("paths").path("/task-drafts/{draftId}")
                .at("/delete/responses").has("204"));
    }

    private void assertSuccessMediaTypes(JsonNode contract) {
        contract.path("paths").forEach(path -> path.forEach(operation -> {
            String id = operation.path("operationId").asText();
            operation.path("responses").properties().forEach(entry -> {
                String status = entry.getKey();
                var response = entry.getValue();
                if (status.equals("204")) {
                    assertFalse(response.has("content"), id);
                } else if (status.startsWith("2")) {
                    var content = response.path("content");
                    if (id.equals("stream")) {
                        assertTrue(content.has("text/event-stream"), id);
                    } else if ("binary".equals(content.at("/*~1*/schema/format").asText())) {
                        assertFalse(content.has("application/json"), id);
                    } else {
                        assertTrue(content.has("application/json"), id);
                        assertFalse(content.has("*/*"), id);
                    }
                }
            });
        }));
        for (String path : List.of("/posts/{postId}/images/{fileId}", "/users/{userId}/avatar",
                "/tasks/{taskId}/completion/{proofId}/images/{fileId}", "/disputes/{id}/images/{fileId}",
                "/conversations/{conversationId}/messages/{messageId}/images/{fileId}")) {
            var responses = contract.path("paths").path(path).at("/get/responses");
            assertEquals("binary", responses.at("/200/content/*~1*/schema/format").asText(), path);
            for (String status : List.of("400", "404")) {
                assertEquals("#/components/schemas/ErrorResponse",
                        responses.path(status).at("/content/application~1json/schema/$ref").asText(), path);
            }
        }
    }

    private void assertTokenAuthContract(JsonNode contract) {
        var paths = contract.path("paths");
        for (String action : List.of("login", "refresh", "logout")) {
            var operation = paths.path("/auth/token/" + action).path("post");
            assertFalse(operation.has("security"), action);
            assertTrue(operation.at("/requestBody/content").has("application/json"), action);
            assertEquals(!action.equals("logout"), operation.at("/requestBody/required").asBoolean(), action);
            assertEquals("no-store",
                    operation.at("/responses/200/headers/Cache-Control/schema/enum/0").asText(), action);
            assertSuccessSchema(contract, "/auth/token/" + action, "post", "200");
        }

        var schemas = contract.at("/components/schemas");
        assertEquals("#/components/schemas/TokenLoginView",
                schemas.at("/ApiResponseTokenLoginView/properties/data/$ref").asText());
        var view = schemas.at("/TokenLoginView/properties");
        for (String field : List.of("accessToken", "expiresIn", "refreshToken", "refreshExpiresIn")) {
            assertTrue(view.has(field), field);
        }
        assertTrue(paths.path("/auth/token/refresh").at("/post/responses").has("401"));
        assertTrue(paths.path("/auth/token/login").at("/post/responses").has("429"));
    }

    private void assertRegistrationContract(JsonNode contract) {
        var paths = contract.path("paths");
        var verify = paths.path("/auth/register/verify-code").path("post");
        assertFalse(verify.has("security"));
        assertEquals("no-store", verify.at("/responses/200/headers/Cache-Control/schema/enum/0").asText());
        assertSuccessSchema(contract, "/auth/register/verify-code", "post", "200");
        assertSuccessSchema(contract, "/auth/register/confirm", "post", "201");
        var confirm = paths.path("/auth/register/confirm").path("post");
        assertFalse(confirm.has("security"));
        assertTrue(confirm.path("responses").has("422"));
        var schemas = contract.at("/components/schemas");
        var request = schemas.at("/ConfirmRegistrationRequest/properties");
        assertEquals("^[A-Za-z0-9_-]{43}$", request.at("/registrationToken/pattern").asText());
        for (String field : List.of("email", "password", "nickname")) {
            assertEquals(schemas.at("/RegisterRequest/properties").path(field), request.path(field));
        }
    }

    private void assertPasswordResetContract(JsonNode contract) {
        var paths = contract.path("paths");
        for (String action : List.of("verify-code", "confirm", "reset")) {
            var path = "/auth/password/" + action;
            assertFalse(paths.path(path).path("post").has("security"));
            assertSuccessSchema(contract, path, "post", "200");
        }
        assertEquals("no-store", paths.path("/auth/password/verify-code")
                .at("/post/responses/200/headers/Cache-Control/schema/enum/0").asText());
        var schemas = contract.at("/components/schemas");
        var confirm = schemas.at("/ConfirmPasswordResetRequest/properties");
        assertEquals(120, confirm.at("/email/maxLength").asInt());
        assertEquals("^[A-Za-z0-9_-]{43}$", confirm.at("/resetToken/pattern").asText());
        assertEquals(schemas.at("/ResetPasswordRequest/properties/newPassword"), confirm.path("newPassword"));
    }

    private void assertAccountValidation(JsonNode schemas) {
        for (String type : List.of("EmailRequest", "EmailCodeRequest", "RegisterRequest", "ConfirmRegistrationRequest",
                "ResetPasswordRequest", "ConfirmPasswordResetRequest", "LoginRequest", "TokenLoginRequest")) {
            var email = schemas.path(type).at("/properties/email");
            assertEquals("email", email.path("format").asText(), type);
            assertEquals(1, email.path("minLength").asInt(), type);
            assertEquals(120, email.path("maxLength").asInt(), type);
        }
        var password = schemas.at("/RegisterRequest/properties/password");
        assertEquals("^(?=.*[A-Za-z])(?=.*[0-9])[!-~]{8,32}$", password.path("pattern").asText());
        assertEquals(8, password.path("minLength").asInt());
        assertEquals(32, password.path("maxLength").asInt());
        for (String type : List.of("ResetPasswordRequest", "ChangePasswordRequest")) {
            assertEquals(password, schemas.path(type).at("/properties/newPassword"));
        }
        for (String type : List.of("LoginRequest", "TokenLoginRequest")) {
            assertFalse(schemas.path(type).at("/properties/password").has("pattern"));
        }
        for (String type : List.of("RegisterRequest", "ResetPasswordRequest", "EmailCodeRequest")) {
            assertEquals("^[0-9]{6}$", schemas.path(type).at("/properties/code/pattern").asText());
        }
        assertEquals("^[0-9]{6,20}$",
                schemas.at("/CreateVerificationRequest/properties/studentNumber/pattern").asText());
        for (String type : List.of("RegisterRequest", "ConfirmRegistrationRequest", "UpdateUserProfileRequest")) {
            var field = schemas.path(type).at("/properties/nickname");
            assertEquals(1, field.path("minLength").asInt(), type);
            assertEquals(20, field.path("maxLength").asInt(), type);
        }
        var nickname = schemas.at("/RegisterRequest/properties/nickname/pattern").asText();
        assertFalse(nickname.isBlank() || nickname.contains("(?U)"));
        assertEquals(nickname, schemas.at("/UpdateUserProfileRequest/properties/nickname/pattern").asText());
        assertEquals(nickname, schemas.at("/CreateVerificationRequest/properties/realName/pattern").asText());
    }

    private void assertRequestFields(JsonNode schemas) throws Exception {
        var post = schemas.path("UpdatePostRequest");
        assertTrue(strings(post.path("required")).contains("tags"));
        assertFalse(strings(post.path("required")).contains("keepFileIds"));
        var ids = post.at("/properties/keepFileIds");
        assertEquals(List.of("array", "null"), strings(ids.path("type")));
        assertEquals(9, ids.path("maxItems").asInt());
        assertEquals("string", ids.at("/items/type").asText());
        assertEquals("uuid", ids.at("/items/format").asText());
        var request = json.readValue("""
                {"title":"标题","content":"正文","tags":[],"keepFileIds":null}
                """, UpdatePostRequest.class);
        assertTrue(validator.validate(request).isEmpty());
        var invalid = json.readValue("""
                {"title":"标题","content":"正文","tags":[],"keepFileIds":[null]}
                """, UpdatePostRequest.class);
        assertFalse(validator.validate(invalid).isEmpty());

        assertTrue(strings(schemas.at("/CreateReport/required")).contains("targetId"));
        var disable = schemas.at("/PunishReportRequest/properties/disableAccount");
        assertEquals(List.of("boolean", "null"), strings(disable.path("type")));
        assertEquals(json.valueToTree(false), disable.path("default"));
        for (String body : List.of("{}", "{\"disableAccount\":null}")) {
            assertFalse(json.readValue(body, PunishReportRequest.class).disableAccount());
        }

        assertEquals("string", schemas.at("/CreateTaskRequest/properties/category/type").asText());
        assertTrue(strings(schemas.at("/CreateTaskRequest/required")).contains("category"));
        assertEquals("null", schemas.at("/SaveTaskDraftRequest/properties/category/oneOf/1/type").asText());
        assertEquals("#/components/schemas/MessageInput",
                schemas.at("/SendMessageRequest/properties/content/items/$ref").asText());
        assertEquals(6, schemas.at("/MessagePart/oneOf").size());
        assertEquals(6, schemas.at("/MessageInput/oneOf").size());
        assertEquals("task", schemas.at("/MessageTask/properties/type/enum/0").asText());
    }

    private void assertCommunityAndAccountContract(JsonNode contract) {
        var paths = contract.path("paths");
        for (String path : List.of("/users/{userId}/posts", "/users/{userId}/followers",
                "/users/{userId}/following", "/posts/{postId}/replies/{rootReplyId}/children")) {
            assertSuccessSchema(contract, path, "get", "200");
            assertFalse(paths.path(path).path("get").has("security"), path);
        }
        assertTrue(paths.path("/users/search").path("get").has("security"));
        for (String view : List.of("ContentItemView", "PostView")) {
            var fields = contract.at("/components/schemas/" + view + "/properties");
            assertEquals("integer", fields.at("/markCount/type").asText(), view);
        }
        assertEquals("boolean", contract.at("/components/schemas/ContentItemView/properties/viewerMarked/type")
                .asText());
        assertEquals(List.of("boolean", "null"),
                strings(contract.at("/components/schemas/PostView/properties/viewerMarked/type")));
        var cancel = paths.path("/verifications/current").path("delete");
        assertTrue(cancel.path("responses").has("409"));
        assertTrue(cancel.path("parameters").valueStream().anyMatch(param ->
                param.path("name").asText().equals("verificationId") && param.path("in").asText().equals("query")
                        && param.path("required").asBoolean() && param.at("/schema/format").asText().equals("uuid")));
        var update = paths.path("/posts/{postId}").path("put");
        assertEquals("updatePost", update.path("operationId").asText());
        assertTrue(update.at("/requestBody/content").has("application/json"));
        assertTrue(update.at("/requestBody/content").has("multipart/form-data"));
        assertFalse(paths.has("/posts/{postId}/replies/{replyId}/accept"));
    }

    private void assertSuccessSchema(JsonNode contract, String path, String method, String status) {
        var response = contract.path("paths").path(path).path(method).path("responses").path(status);
        assertTrue(response.at("/content/application~1json/schema").has("$ref"), method + " " + path);
    }

    private byte[] load(String path) throws Exception {
        return mvc.perform(get(path)).andExpect(status().isOk()).andReturn().getResponse().getContentAsByteArray();
    }
}
