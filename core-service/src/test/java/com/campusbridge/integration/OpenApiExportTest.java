package com.campusbridge.integration;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.swagger.v3.core.util.Yaml31;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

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
    private static final Path CONTRACT = Path.of("../docs/openapi.yaml");

    @Autowired private MockMvc mvc;
    @Autowired private ObjectMapper json;

    @Test
    void exportMatchesTheRunningContract() throws Exception {
        byte[] liveJson = load("/v3/api-docs");
        byte[] liveYaml = load("/v3/api-docs.yaml");
        JsonNode contract = json.readTree(liveJson);
        assertEquals(contract, Yaml31.mapper().readTree(liveYaml));
        assertEquals("/api/v1", contract.at("/servers/0/url").asText());
        assertFalse(contract.path("paths").propertyStream()
                .anyMatch(entry -> entry.getKey().startsWith("/api/v1/")));
        assertUploadErrors(contract);
        assertNewSuccessResponses(contract);
        assertCommunityAndAccountContract(contract);
        assertTrue(contract.at("/components/schemas/TaskFulfillmentView/properties")
                .has("confirmationTimeoutRemindedAt"));

        if (Boolean.getBoolean("updateOpenApi")) {
            Files.write(CONTRACT, liveYaml);
        }
        assertArrayEquals(Files.readAllBytes(CONTRACT), liveYaml,
                "Run OpenApiExportTest with -DupdateOpenApi=true to regenerate docs/openapi.yaml");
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
        List<String> reads = List.of("/task-drafts", "/task-drafts/{draftId}", "/tasks/{taskId}/fulfillments",
                "/users/me/fulfillments", "/fulfillments/{fulfillmentId}", "/admin/posts/{id}",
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

    private void assertCommunityAndAccountContract(JsonNode contract) {
        var paths = contract.path("paths");
        for (String path : List.of("/users/{userId}/posts", "/users/{userId}/followers",
                "/users/{userId}/following", "/posts/{postId}/replies/{rootReplyId}/children")) {
            assertSuccessSchema(contract, path, "get", "200");
            assertFalse(paths.path(path).path("get").has("security"), path);
        }
        assertTrue(paths.path("/users/search").path("get").has("security"));
        var update = paths.path("/posts/{postId}").path("put");
        assertEquals("updatePost", update.path("operationId").asText());
        assertTrue(update.at("/requestBody/content").has("application/json"));
        assertTrue(update.at("/requestBody/content").has("multipart/form-data"));
        assertTrue(contract.path("components").path("schemas").path("UpdatePostRequest")
                .path("properties").has("keepFileIds"));
        assertFalse(paths.has("/posts/{postId}/replies/{replyId}/accept"));
    }

    private void assertSuccessSchema(JsonNode contract, String path, String method, String status) {
        var response = contract.path("paths").path(path).path(method).path("responses").path(status);
        var mediaTypes = response.path("content").elements();
        assertTrue(mediaTypes.hasNext(), method + " " + path);
        assertTrue(mediaTypes.next().path("schema").has("$ref"), method + " " + path);
    }

    private byte[] load(String path) throws Exception {
        return mvc.perform(get(path)).andExpect(status().isOk()).andReturn().getResponse().getContentAsByteArray();
    }
}
