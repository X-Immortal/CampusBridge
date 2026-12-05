package com.campusbridge.core.integration;

import com.campusbridge.core.common.ErrorResponse;
import com.campusbridge.core.account.security.UserPrincipal;
import com.campusbridge.core.common.ErrorCode;
import io.swagger.v3.core.converter.ModelConverters;
import io.swagger.v3.core.util.Yaml31;
import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.media.ComposedSchema;
import io.swagger.v3.oas.models.headers.Header;
import io.swagger.v3.oas.models.media.Content;
import io.swagger.v3.oas.models.media.IntegerSchema;
import io.swagger.v3.oas.models.media.MediaType;
import io.swagger.v3.oas.models.media.Schema;
import io.swagger.v3.oas.models.media.StringSchema;
import io.swagger.v3.oas.models.responses.ApiResponse;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import io.swagger.v3.oas.models.servers.Server;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springdoc.core.utils.SpringDocUtils;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Exports the actual Spring MVC mappings without connecting to external services. */
@SpringBootTest(properties = {
        "springdoc.paths-to-match=/api/v1/**",
        "springdoc.override-with-generic-response=false",
        "springdoc.default-flat-param-object=true",
        "springdoc.writer-with-order-by-keys=true"
})
@AutoConfigureMockMvc(addFilters = false)
@ActiveProfiles("test")
@EnabledIfSystemProperty(named = "exportOpenApi", matches = "true")
class OpenApiExportTest {
    private static final Set<String> EDIT_REQUIRED_FIELDS = Set.of("title", "description", "campus",
            "location", "deadline", "completionStandard", "requiresProof");
    private static final Set<String> PUBLIC_READS = Set.of("/api/v1/tasks", "/api/v1/tasks/{taskId}",
            "/api/v1/posts", "/api/v1/posts/{postId}", "/api/v1/posts/{postId}/images/{fileId}",
            "/api/v1/users/{userId}/profile", "/api/v1/users/{userId}/avatar", "/api/v1/users/{userId}/tasks",
            "/api/v1/users/{userId}/reviews", "/api/v1/users/{userId}/review-summary");
    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private RequestMappingHandlerMapping requestMappingHandlerMapping;

    @Test
    void exportEveryApplicationRoute() throws Exception {
        byte[] yaml = mockMvc.perform(get("/v3/api-docs.yaml"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsByteArray();
        OpenAPI api = Yaml31.mapper().readValue(yaml, OpenAPI.class);
        var expected = new TreeSet<String>();
        requestMappingHandlerMapping.getHandlerMethods().forEach((mapping, method) -> {
            mapping.getPatternValues().stream().filter(path -> path.startsWith("/api/v1/"))
                    .forEach(path -> mapping.getMethodsCondition().getMethods()
                            .forEach(verb -> expected.add(verb.name() + " " + path)));
        });
        var actual = new TreeSet<String>();
        api.getPaths().forEach((path, item) -> item.readOperationsMap()
                .forEach((verb, operation) -> actual.add(verb.name() + " " + path)));
        assertEquals(expected, actual, "OpenAPI must contain every application route and no invented route");
        api.getPaths().forEach((path, item) -> item.readOperations().forEach(operation -> {
            assertEquals(false, operation.getSummary() == null || operation.getSummary().isBlank(), path);
            assertEquals(false, operation.getTags() == null || operation.getTags().isEmpty(), path);
        }));
        assertSplitContracts(api);
        assertEquals(null, api.getPaths().get("/api/v1/auth/csrf").getGet().getParameters());
        assertPagedItems(api, "/api/v1/tasks", "TaskView");
        assertPagedItems(api, "/api/v1/users/me/tasks", "TaskView");
        assertPagedItems(api, "/api/v1/posts", "PostView");
        assertPagedItems(api, "/api/v1/points/transactions", "PointTransactionView");
        var schemas = api.getComponents().getSchemas();
        Set<String> entities = Set.of("Message", "UserBlock", "TaskApplication", "TaskFulfillment", "CompletionProof",
                "TaskDispute", "TaskHistory", "Review", "PointAccount", "PointTransaction", "PostInteraction",
                "ContentReport", "ModerationDecision", "ReviewTicket", "TaskPageView", "UserPrincipal");
        assertEquals(Set.of(), schemas.keySet().stream().filter(entities::contains)
                .collect(java.util.stream.Collectors.toSet()));
        assertEquals(Set.of("code", "message", "errors", "meta"),
                schemas.get("ErrorResponse").getProperties().keySet());
        assertEquals(Set.of("field", "message"), schemas.get("ValidationError").getProperties().keySet());
        assertEquals(false, schemas.get("ReportDecisionView").getProperties().containsKey("handlerId"));
        var loginErrors = api.getPaths().get("/api/v1/auth/login").getPost().getResponses();
        assertEquals(Set.of("Retry-After"), loginErrors.get("429").getHeaders().keySet());
        assertEquals(true, loginErrors.containsKey("503"));

        Schema<?> update = api.getComponents().getSchemas().get("UpdateTaskRequest");
        assertEquals(EDIT_REQUIRED_FIELDS, Set.copyOf(update.getRequired()));
        assertEquals(Set.of("title", "description", "campus", "location", "deliveryLocation", "routeHint", "deadline",
                "rewardDescription", "completionStandard", "requiresProof"), update.getProperties().keySet());
        assertEquals(false, api.getComponents().getSchemas().get("LoginView").getProperties().containsKey("email"));
        assertEquals(Set.of("string", "null"),
                update.getProperties().get("rewardDescription").getTypes());
        Schema<?> draft = api.getComponents().getSchemas().get("SaveTaskDraftRequest");
        assertEquals("#/components/schemas/SaveTaskDraftRequest",
                api.getPaths().get("/api/v1/tasks/drafts").getPost()
                        .getRequestBody().getContent().get("application/json").getSchema().get$ref());
        assertEquals(null, draft.getRequired());
        assertEquals(null, draft.getProperties().get("title").getPattern());
        assertEquals("#/components/schemas/ResendTaskRequest",
                api.getPaths().get("/api/v1/tasks/{taskId}/resend").getPost()
                        .getRequestBody().getContent().get("application/json").getSchema().get$ref());
        assertEquals(true, api.getPaths().get("/api/v1/tasks/{taskId}/resend").getPost()
                .getRequestBody().getRequired());
        assertEquals(null, api.getPaths().get("/api/v1/tasks/{taskId}").getDelete());
        assertEquals(null, api.getPaths().get("/api/v1/posts/{postId}").getPatch());
        assertEquals("#/components/schemas/UpdatePostRequest",
                api.getPaths().get("/api/v1/posts/{postId}").getPut()
                        .getRequestBody().getContent().get("application/json").getSchema().get$ref());
        var postUpdate = schemas.get("UpdatePostRequest");
        assertEquals(Set.of("title", "content"), Set.copyOf(postUpdate.getRequired()));
        assertEquals(Set.of("title", "content"), postUpdate.getProperties().keySet());
        assertEquals(Set.of("fulfillmentId", "rating", "comment"),
                schemas.get("CreateReviewRequest").getProperties().keySet());
        assertEquals(false, api.getComponents().getSchemas().get("CreateVerificationRequest")
                .getProperties().containsKey("campusEmailValid"));
        assertEquals(Set.of("page", "size", "types", "unreadOnly", "keyword"),
                api.getPaths().get("/api/v1/notifications").getGet().getParameters().stream()
                        .map(io.swagger.v3.oas.models.parameters.Parameter::getName)
                        .collect(java.util.stream.Collectors.toSet()));
        assertEquals(Set.of("text/event-stream"), api.getPaths().get("/api/v1/notifications/stream").getGet()
                .getResponses().get("200").getContent().keySet());
        assertEquals(false, api.getComponents().getSchemas().containsKey("SseEmitter"));
        Path output = Path.of("../docs/openapi.yaml");
        Files.createDirectories(output.getParent());
        Files.writeString(output, Yaml31.pretty(api));
    }

    private void assertSplitContracts(OpenAPI api) {
        var paths = api.getPaths();
        assertEquals(Set.of("keyword", "itemTypes", "sortBy", "page", "size"),
                queryParameters(paths.get("/api/v1/content").getGet()));
        assertEquals(Set.of("keyword", "category", "campus", "rewardType", "requiresProof", "sortBy", "page", "size"),
                queryParameters(paths.get("/api/v1/tasks").getGet()));
        var workbench = paths.get("/api/v1/users/me/tasks").getGet();
        assertEquals(Set.of("keyword", "category", "campus", "rewardType", "requiresProof", "sortBy", "page", "size",
                "status"), queryParameters(workbench));
        assertEquals(true, workbench.getSecurity().get(0).containsKey("bearerAuth"));
        assertEquals(Set.of("application/json"), requestMedia(api, "/api/v1/tasks/{taskId}/cancel"));
        assertEquals(false, Boolean.TRUE.equals(paths.get("/api/v1/tasks/{taskId}/cancel").getPost()
                .getRequestBody().getRequired()));
        assertEquals(Set.of("application/json"), requestMedia(api, "/api/v1/conversations/{conversationId}/messages"));
        assertEquals(Set.of("multipart/form-data"),
                requestMedia(api, "/api/v1/conversations/{conversationId}/messages/image"));
        assertEquals(Set.of("application/json"), requestMedia(api, "/api/v1/disputes/{id}/evidence"));
        assertEquals(Set.of("multipart/form-data"), requestMedia(api, "/api/v1/disputes/{id}/evidence/images"));
        assertEquals(Set.of("application/json"), requestMedia(api, "/api/v1/admin/reports/{id}/dismiss"));
        assertEquals(Set.of("application/json"), requestMedia(api, "/api/v1/admin/reports/{id}/punish"));
        assertEquals(null, paths.get("/api/v1/admin/reports/{id}/resolve"));
        assertEquals(null, paths.get("/api/v1/posts/{postId}/close").getPost().getRequestBody());
        assertEquals(null, paths.get("/api/v1/posts/{postId}/reopen").getPost().getRequestBody());
    }

    private Set<String> queryParameters(io.swagger.v3.oas.models.Operation operation) {
        return operation.getParameters().stream().filter(parameter -> "query".equals(parameter.getIn()))
                .map(io.swagger.v3.oas.models.parameters.Parameter::getName)
                .collect(java.util.stream.Collectors.toSet());
    }

    private Set<String> requestMedia(OpenAPI api, String path) {
        return api.getPaths().get(path).getPost().getRequestBody().getContent().keySet();
    }

    private void assertPagedItems(OpenAPI api, String path, String item) {
        var schemas = api.getComponents().getSchemas();
        String response = api.getPaths().get(path).getGet().getResponses()
                .get("200").getContent().get("*/*").getSchema().get$ref();
        Schema<?> envelope = schemas.get(response.substring(response.lastIndexOf('/') + 1));
        String page = envelope.getProperties().get("data").get$ref();
        Schema<?> result = schemas.get(page.substring(page.lastIndexOf('/') + 1));
        assertEquals(Set.of("items", "page", "size", "total"), result.getProperties().keySet());
        assertEquals("#/components/schemas/" + item, result.getProperties().get("items").getItems().get$ref());
    }

    @TestConfiguration
    static class ExportConfiguration {
        @Bean
        OpenAPI apiDefinition() {
            SpringDocUtils.getConfig().addRequestWrapperToIgnore(UserPrincipal.class)
                    .addAnnotationsToIgnore(AuthenticationPrincipal.class);
            return new OpenAPI()
                    .info(new Info().title("CampusBridge HTTP API").version("1.0")
                            .description("由当前 Controller 与 DTO 导出。请求与响应使用具体 DTO；"
                                    + "业务必填与跨字段规则见 docs/core/srs.md，字段结构见各接口 Schema。"))
                    .servers(List.of(new Server().url("/")))
                    .components(new Components().addSecuritySchemes("bearerAuth", new SecurityScheme()
                            .type(SecurityScheme.Type.HTTP).scheme("bearer").bearerFormat("JWT"))
                            .addSecuritySchemes("csrfHeader", apiKey(SecurityScheme.In.HEADER, "X-XSRF-TOKEN"))
                            .addSecuritySchemes("csrfCookie", apiKey(SecurityScheme.In.COOKIE, "XSRF-TOKEN"))
                            .addSecuritySchemes("refreshCookie", apiKey(SecurityScheme.In.COOKIE, "CB-REFRESH")));
        }

        @Bean
        OpenApiCustomizer securityAndErrors() {
            return api -> {
                api.getPaths().get("/api/v1/auth/csrf").getGet().setParameters(null);
                api.getComponents().getSchemas().remove("CsrfToken");
                ModelConverters.getInstance().readAll(ErrorResponse.class)
                        .forEach(api.getComponents()::addSchemas);
                api.getPaths().forEach((path, item) -> item.readOperationsMap().forEach((verb, operation) -> {
                    boolean publicRead = verb.name().equals("GET") && PUBLIC_READS.contains(path);
                    boolean publicRoute = publicRead || path.startsWith("/api/v1/auth/")
                            || path.startsWith("/api/v1/home/") || path.equals("/api/v1/content");
                    if (!publicRoute) {
                        operation.addSecurityItem(new SecurityRequirement().addList("bearerAuth"));
                        operation.getResponses().addApiResponse("401", error("未认证或访问令牌无效"));
                    }
                    if (Set.of("/api/v1/auth/login", "/api/v1/auth/refresh", "/api/v1/auth/logout").contains(path)) {
                        var cookies = new SecurityRequirement().addList("csrfCookie").addList("csrfHeader");
                        if (path.endsWith("/refresh")) {
                            cookies.addList("refreshCookie");
                        }
                        operation.addSecurityItem(cookies);
                        operation.getResponses().addApiResponse("403", error("CSRF 验证失败"));
                    }
                    if (path.startsWith("/api/v1/admin/")) {
                        operation.setDescription(operation.getDescription() == null
                                ? "需要当前账号具有 ADMIN 角色。"
                                : operation.getDescription() + "\n\n需要当前账号具有 ADMIN 角色。");
                        operation.getResponses().addApiResponse("403", error("账号无管理权限"));
                    }
                    for (int status : businessErrorStatuses(path, verb.name())) {
                        var failure = error(switch (status) {
                            case 422 -> "内容命中业务限制";
                            case 429 -> "请求过于频繁，请稍后重试";
                            case 502 -> ErrorCode.EMAIL_SEND_FAILED.getDefaultMessage();
                            default -> ErrorCode.fromHttpStatus(org.springframework.http.HttpStatusCode.valueOf(status))
                                    .getDefaultMessage();
                        });
                        if (status == 429) {
                            failure.addHeaderObject("Retry-After",
                                    new Header().description("等待秒数").schema(new IntegerSchema()));
                        }
                        operation.getResponses().putIfAbsent(Integer.toString(status), failure);
                    }
                    if (operation.getResponses().containsKey("204")) {
                        operation.getResponses().get("204").setContent(null);
                    }
                }));
            };
        }

        @Bean
        OpenApiCustomizer taskUpdateSchema() {
            return api -> {
                var schemas = api.getComponents().getSchemas();
                for (String name : List.of("CreateTaskRequest", "UpdateTaskRequest", "SaveTaskDraftRequest")) {
                    Schema<?> model = schemas.get(name);
                    var fields = model.getProperties();
                    if (!name.equals("UpdateTaskRequest")) {
                        fields.get("matchingMode").setDescription("省略时沿用品类默认模式");
                        var amount = fields.get("rewardAmount");
                        amount.setType(null);
                        amount.setTypes(new LinkedHashSet<>(List.of("integer", "null")));
                        amount.setMinimum(java.math.BigDecimal.ONE);
                        amount.setDescription("积分任务正式提交时须填正整数，其他类型留空");
                    }
                    var description = fields.get("rewardDescription");
                    description.setType(null);
                    description.setTypes(new LinkedHashSet<>(List.of("string", "null")));
                    description.setDescription("线下报酬正式提交时须填写说明，其他类型可省略或清空");
                    if (!name.equals("SaveTaskDraftRequest")) {
                        var text = List.of("title", "description", "campus", "location", "completionStandard");
                        for (String field : text) {
                            fields.get(field).setMinLength(1);
                        }
                    }
                }
                Schema<?> resend = schemas.get("ResendTaskRequest");
                resend.getProperties().get("deadline")
                        .setDescription("新的招募截止时间，须晚于当前时间");
            };
        }

        @Bean
        OpenApiCustomizer notificationStreamSchema() {
            return api -> {
                api.getComponents().getSchemas().remove("SseEmitter");
                var data = new ComposedSchema().addOneOfItem(new StringSchema())
                        .addOneOfItem(new Schema<>().$ref("#/components/schemas/NotificationView"));
                api.getPaths().get("/api/v1/notifications/stream").getGet().getResponses()
                        .addApiResponse("200", new ApiResponse().description("连接确认与通知事件流")
                                .content(new Content().addMediaType(
                                        "text/event-stream", new MediaType().schema(data))));
            };
        }

        @Bean
        OpenApiCustomizer notificationSchema() {
            return api -> {
                var schemas = api.getComponents().getSchemas();
                Schema<?> view = schemas.get("NotificationView");
                Schema<?> readAt = view.getProperties().get("readAt");
                readAt.setType(null);
                readAt.setTypes(new LinkedHashSet<>(List.of("string", "null")));
                Schema<?> history = schemas.get("TaskHistoryView");
                history.addRequiredItem("eventType");
                Schema<?> note = history.getProperties().get("note");
                note.setType(null);
                note.setTypes(new LinkedHashSet<>(List.of("string", "null")));
                note.setMaxLength(500);
            };
        }

        private List<Integer> businessErrorStatuses(String path, String method) {
            return switch (path) {
                case "/api/v1/notifications", "/api/v1/content", "/api/v1/users/me/tasks" -> List.of(400);
                case "/api/v1/notifications/stream", "/api/v1/chat/ws-ticket" -> List.of(503);
                case "/api/v1/tasks/{taskId}/cancel", "/api/v1/tasks/{taskId}/resend" -> List.of(400, 403, 404, 409);
                case "/api/v1/posts/{postId}/close", "/api/v1/posts/{postId}/reopen" -> List.of(400, 403, 404, 409);
                case "/api/v1/disputes/{id}/evidence", "/api/v1/disputes/{id}/evidence/images",
                        "/api/v1/admin/reports/{id}/dismiss", "/api/v1/admin/reports/{id}/punish" ->
                        List.of(400, 403, 404, 409);
                case "/api/v1/conversations/{conversationId}/messages",
                        "/api/v1/conversations/{conversationId}/messages/image" -> List.of(400, 403, 404);
                case "/api/v1/notifications/{notificationId}/read" -> List.of(400, 404);
                case "/api/v1/auth/login" -> List.of(400, 401, 429, 503);
                case "/api/v1/auth/refresh" -> List.of(401, 503);
                case "/api/v1/auth/logout" -> List.of(503);
                case "/api/v1/auth/register" -> List.of(400, 409, 500, 503);
                case "/api/v1/auth/register/send-code", "/api/v1/auth/password/send-code",
                        "/api/v1/account/email" -> List.of(400, 429, 502, 503);
                case "/api/v1/auth/password/reset", "/api/v1/account/email/confirm" -> List.of(400, 503);
                case "/api/v1/tasks/{taskId}/reviews" -> method.equals("GET")
                        ? List.of(403, 404) : List.of(400, 403, 404, 409, 422);
                case "/api/v1/users/{userId}/reviews" -> List.of(400, 404);
                case "/api/v1/users/{userId}/review-summary" -> List.of(404);
                case "/api/v1/points/transactions" -> List.of(400);
                case "/api/v1/verifications" -> method.equals("GET")
                        ? List.of(404) : List.of(400, 409, 500, 502);
                case "/api/v1/verifications/current",
                        "/api/v1/admin/verifications/{id}/approve",
                        "/api/v1/admin/verifications/{id}/reject" -> List.of(400, 404, 409, 500);
                default -> List.of();
            };
        }

        private SecurityScheme apiKey(SecurityScheme.In in, String name) {
            return new SecurityScheme().type(SecurityScheme.Type.APIKEY).in(in).name(name);
        }

        private ApiResponse error(String description) {
            return new ApiResponse().description(description).content(new Content()
                    .addMediaType("application/json", new MediaType()
                            .schema(new Schema<>().$ref("#/components/schemas/ErrorResponse"))));
        }
    }
}
