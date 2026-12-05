package com.campusbridge.core.common;

import com.campusbridge.core.common.ApiResponse;
import com.campusbridge.core.common.ErrorCode;
import com.campusbridge.core.common.ErrorResponse;
import com.campusbridge.core.common.PagedResult;
import com.campusbridge.core.community.dto.view.PostView;
import com.campusbridge.core.common.dto.view.UnreadCountView;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class ApiResponseSerializationTest {
    private final ObjectMapper mapper = new ObjectMapper().findAndRegisterModules();

    @Test
    void emptySuccessPreservesEnvelopeAndExplicitNullData() {
        try (var scope = MDC.putCloseable("traceId", "test-success")) {
            assertSuccessEnvelope(mapper.valueToTree(ApiResponse.success()));
        }
    }

    private void assertSuccessEnvelope(JsonNode json) {

        assertThat(json.properties()).extracting(java.util.Map.Entry::getKey)
                .containsExactlyInAnyOrder("code", "message", "data", "meta");
        assertThat(json.get("code").asText()).isEqualTo("SUCCESS");
        assertThat(json.get("message").asText()).isEqualTo("OK");
        assertThat(json.get("data").isNull()).isTrue();
        assertThat(json.at("/meta/requestId").asText()).isEqualTo("test-success");
        assertThat(json.at("/meta/timestamp").isMissingNode()).isFalse();
    }

    @Test
    void businessErrorUsesSeparateEnvelope() {
        JsonNode json = mapper.valueToTree(ErrorResponse.of(ErrorCode.VERIFICATION_NOT_FOUND,
                "认证记录不存在", null));

        assertThat(json.get("code").asText()).isEqualTo("VERIFICATION_NOT_FOUND");
        assertThat(json.get("message").asText()).isEqualTo("认证记录不存在");
        assertThat(json.has("data")).isFalse();
        assertThat(json.has("errors")).isTrue();
        assertThat(json.at("/meta/requestId").isNull()).isTrue();
    }

    @Test
    void unreadCountUsesIndependentResourceCount() {
        JsonNode json = mapper.valueToTree(ApiResponse.success(new UnreadCountView(4)));

        assertThat(json.at("/data/unreadCount").asLong()).isEqualTo(4);
        assertThat(json.at("/data").size()).isEqualTo(1);
    }

    @Test
    void nestedPaginationRetainsTypedItemsDuringJsonRoundTrip() throws Exception {
        var post = new PostView(7L, null, null, null, "校园活动", null, null,
                null, null, null, null, null, null);
        ApiResponse<PagedResult<PostView>> response =
                ApiResponse.success(new PagedResult<>(List.of(post), 1, 20, 1L));

        ApiResponse<PagedResult<PostView>> decoded = mapper.readValue(
                mapper.writeValueAsString(response), new TypeReference<ApiResponse<PagedResult<PostView>>>() {});

        assertThat(decoded.getData().getItems().get(0).title()).isEqualTo("校园活动");
        assertThat(decoded.getData().getTotal()).isEqualTo(1L);
        assertThat(decoded.getData().getPage()).isEqualTo(1);
    }
}
