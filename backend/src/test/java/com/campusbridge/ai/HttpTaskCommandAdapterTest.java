package com.campusbridge.ai;

import com.campusbridge.ai.config.AiProperties;
import com.campusbridge.ai.domain.DraftField;
import com.campusbridge.ai.domain.TaskDraft;
import com.campusbridge.ai.tool.HttpTaskCommandAdapter;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

/**
 * 覆盖 {@link HttpTaskCommandAdapter} 通过 HTTP 调 1.0 控制器建单、凭据/Trace 透传、隐私脱敏与错误映射。
 */
class HttpTaskCommandAdapterTest {

    @Test
    void forwardsAuthorizationAndTraceHeadersAndRedactsPrivateFields() {
        AiProperties properties = new AiProperties();
        properties.getCore().setBaseUrl("http://core.example:8081/");
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        HttpTaskCommandAdapter adapter = new HttpTaskCommandAdapter(
                properties, new ObjectMapper(), builder.build(), 8081);

        server.expect(requestTo("http://core.example:8081/api/v1/tasks"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header(HttpHeaders.AUTHORIZATION, "Bearer jwt-123"))
                .andExpect(header("X-Trace-Id", "tr-http-1"))
                .andExpect(jsonPath("$.category").value("ERRAND"))
                .andExpect(jsonPath("$.matchingMode").value("APPLICATION"))
                .andExpect(jsonPath("$.deadline").isString())
                .andExpect(jsonPath("$.requiresProof").isBoolean())
                .andExpect(jsonPath("$.rewardAmount").doesNotExist())
                .andExpect(jsonPath("$.rewardType").value("OFFLINE"))
                .andExpect(jsonPath("$.description").value(org.hamcrest.Matchers.allOf(
                        org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("脚受伤")),
                        org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("502")),
                        org.hamcrest.Matchers.containsString("取件地点：北门菜鸟驿站"),
                        org.hamcrest.Matchers.containsString("完成标准："))))
                .andRespond(withSuccess("""
                        {"code":"SUCCESS","message":"OK","data":{"id":501}}
                        """, MediaType.APPLICATION_JSON));

        TaskDraft draft = AiFixture.completeDraft();
        draft.put(DraftField.GOAL, "我脚受伤住在5号宿舍楼502室，帮取快递，不要暴露门牌号", TaskDraft.Source.USER);
        draft.put(DraftField.DELIVERY_LOCATION, "5号宿舍楼502室门口", TaskDraft.Source.USER);
        draft.put(DraftField.SHARE_DORM_ROOM, false, TaskDraft.Source.USER);

        Long createdId = adapter.createTask(draft, "Bearer jwt-123", "tr-http-1");
        assertThat(createdId).isEqualTo(501L);
        server.verify();
    }

    @Test
    void rejectsMissingAuthorizationHeaderWithoutCallingCore() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        HttpTaskCommandAdapter adapter = new HttpTaskCommandAdapter(
                new AiProperties(), new ObjectMapper(), builder.build(), 8081);

        assertThatThrownBy(() -> adapter.createTask(AiFixture.completeDraft(), " ", "tr-1"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("认证凭据");
        server.verify();
    }

    @Test
    void propagatesCoreErrorReadableMessage() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        HttpTaskCommandAdapter adapter = new HttpTaskCommandAdapter(
                new AiProperties(), new ObjectMapper(), builder.build(), 8081);

        server.expect(requestTo("http://127.0.0.1:8081/api/v1/tasks"))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withStatus(HttpStatus.BAD_REQUEST)
                        .contentType(MediaType.APPLICATION_JSON)
                        .body("""
                                {"code":"VALIDATION_FAILED","message":"请检查填写内容",
                                 "errors":[{"field":"title","message":"请填写标题"}]}
                                """));

        assertThatThrownBy(() -> adapter.createTask(AiFixture.completeDraft(), "Bearer jwt-u", "tr-2"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("请检查填写内容")
                .hasMessageContaining("title: 请填写标题");
        server.verify();
    }
}
