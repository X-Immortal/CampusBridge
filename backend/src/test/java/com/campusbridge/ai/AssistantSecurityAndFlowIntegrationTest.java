package com.campusbridge.ai;

import com.campusbridge.utils.JwtUtil;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 完整 Spring 上下文回归测试，覆盖：
 * P1-1（认证与跨用户归属隔离）、P1-2（K07 送达地点与公开描述隐私保护）、
 * P1-3（终态状态机与取消废止令牌）、P2-1（方案校验）、P2-3（4～5 件顺利建单）、P2-4（异常优先级 400/403/404/409）。
 */
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:campusbridge_agent_sec;MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1"
})
@AutoConfigureMockMvc
@ActiveProfiles("demo")
class AssistantSecurityAndFlowIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper json;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private JwtUtil jwtUtil;

    private String user1Auth;
    private String user2Auth;

    @BeforeEach
    void setUp() throws Exception {
        Integer count = jdbc.queryForObject("SELECT COUNT(*) FROM users WHERE id = 2", Integer.class);
        if (count == null || count == 0) {
            jdbc.update(
                    "INSERT INTO users (id, username, password_hash, email, role, enabled) "
                            + "VALUES (2, 'other_student', 'unused', 'other@example.edu.cn', 'USER', 1)");
        }
        MvcResult login = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"username":"demo_student","password":"password"}
                                """))
                .andExpect(status().isOk())
                .andReturn();
        String token1 = readJson(login).path("data").path("token").asText();
        assertThat(token1).isNotBlank();
        user1Auth = "Bearer " + token1;
        user2Auth = "Bearer " + jwtUtil.generateToken(2L, "USER");
    }

    @Test
    void anonymousBlockedOnProtectedEndpointsWhileReadOnlyRemainsOpen() throws Exception {
        mockMvc.perform(post("/api/assistant")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"goal":"帮我取快递"}
                                """))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/stream").param("sessionId", "s-any"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/events"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/ontology/reload"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/ontology"))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/schema/validate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isOk());
    }

    @Test
    void crossUserAccessReturns403AndDoesNotLeakEventsOrStream() throws Exception {
        String traceId = "tr-sec-" + UUID.randomUUID().toString().substring(0, 8);
        JsonNode start = readJson(mockMvc.perform(post("/api/assistant")
                        .header(HttpHeaders.AUTHORIZATION, user1Auth)
                        .header("X-Trace-Id", traceId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"goal":"明天上午九点去北门菜鸟驿站帮我取3个快递，预算8元",
                                 "context":{"requesterId":2,"viewer":"guest","traceId":"%s"}}
                                """.formatted(traceId)))
                .andExpect(status().isOk())
                .andReturn());
        String sessionId = start.path("sessionId").asText();
        assertThat(start.path("card").path("kind").asText()).isEqualTo("comparison");

        mockMvc.perform(get("/api/assistant/sessions/{id}", sessionId)
                        .header(HttpHeaders.AUTHORIZATION, user2Auth))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("SESSION_FORBIDDEN"));

        mockMvc.perform(post("/api/assistant/sessions/{id}/answers", sessionId)
                        .header(HttpHeaders.AUTHORIZATION, user2Auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"answers":[{"field":"rewardAmount","value":10}]}
                                """))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("SESSION_FORBIDDEN"));

        mockMvc.perform(post("/api/assistant/sessions/{id}/select", sessionId)
                        .header(HttpHeaders.AUTHORIZATION, user2Auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"optionId":"now"}
                                """))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("SESSION_FORBIDDEN"));

        mockMvc.perform(post("/api/assistant/sessions/{id}/confirm", sessionId)
                        .header(HttpHeaders.AUTHORIZATION, user2Auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"token":"fake","idempotencyKey":"k-other"}
                                """))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("SESSION_FORBIDDEN"));

        mockMvc.perform(post("/api/assistant/sessions/{id}/cancel", sessionId)
                        .header(HttpHeaders.AUTHORIZATION, user2Auth))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("SESSION_FORBIDDEN"));

        mockMvc.perform(get("/api/stream")
                        .header(HttpHeaders.AUTHORIZATION, user2Auth)
                        .accept(MediaType.TEXT_EVENT_STREAM)
                        .param("sessionId", sessionId))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("SESSION_FORBIDDEN"));

        mockMvc.perform(get("/api/events")
                        .header(HttpHeaders.AUTHORIZATION, user2Auth)
                        .param("sessionId", sessionId))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("SESSION_FORBIDDEN"));

        JsonNode user2TraceEvents = readJson(mockMvc.perform(get("/api/events")
                        .header(HttpHeaders.AUTHORIZATION, user2Auth)
                        .param("traceId", traceId))
                .andExpect(status().isOk())
                .andReturn());
        assertThat(user2TraceEvents.isArray()).isTrue();
        assertThat(user2TraceEvents).isEmpty();

        JsonNode user2RecentEvents = readJson(mockMvc.perform(get("/api/events")
                        .header(HttpHeaders.AUTHORIZATION, user2Auth))
                .andExpect(status().isOk())
                .andReturn());
        for (JsonNode event : user2RecentEvents) {
            assertThat(event.path("sessionId").asText()).isNotEqualTo(sessionId);
        }
    }

    @Test
    void exceptionStatusCodes400_404_409AreReturnedInsteadOf500() throws Exception {
        mockMvc.perform(post("/api/assistant")
                        .header(HttpHeaders.AUTHORIZATION, user1Auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"goal":"   "}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("GOAL_REQUIRED"));

        mockMvc.perform(get("/api/assistant/sessions/s-nonexistent")
                        .header(HttpHeaders.AUTHORIZATION, user1Auth))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("SESSION_NOT_FOUND"));

        mockMvc.perform(get("/api/events")
                        .header(HttpHeaders.AUTHORIZATION, user1Auth)
                        .param("sessionId", "s-nonexistent"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("SESSION_NOT_FOUND"));

        JsonNode start = readJson(mockMvc.perform(post("/api/assistant")
                        .header(HttpHeaders.AUTHORIZATION, user1Auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"goal":"明天上午九点去北门菜鸟驿站帮我取3个快递，预算8元"}
                                """))
                .andExpect(status().isOk())
                .andReturn());
        String sessionId = start.path("sessionId").asText();

        mockMvc.perform(post("/api/assistant/sessions/{id}/select", sessionId)
                        .header(HttpHeaders.AUTHORIZATION, user1Auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"optionId":"friend"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_OPTION"));

        mockMvc.perform(post("/api/assistant/sessions/{id}/confirm", sessionId)
                        .header(HttpHeaders.AUTHORIZATION, user1Auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"token":"unused","idempotencyKey":"k-proposing"}
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("INVALID_SESSION_STATE"));

        JsonNode confirmation = readJson(mockMvc.perform(post("/api/assistant/sessions/{id}/select", sessionId)
                        .header(HttpHeaders.AUTHORIZATION, user1Auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"optionId":"now"}
                                """))
                .andExpect(status().isOk())
                .andReturn());
        String token = confirmation.path("card").path("token").path("value").asText();

        mockMvc.perform(post("/api/assistant/sessions/{id}/cancel", sessionId)
                        .header(HttpHeaders.AUTHORIZATION, user1Auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"reason":"改主意了"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.state").value("CANCELLED"));

        mockMvc.perform(post("/api/assistant/sessions/{id}/confirm", sessionId)
                        .header(HttpHeaders.AUTHORIZATION, user1Auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"token":"%s","idempotencyKey":"k-after-cancel"}
                                """.formatted(token)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("SESSION_CANCELLED"));
    }

    @Test
    void privacyBlocksDeliveryDormRoomAndNeverLeaksRawGoalIntoPublicTask() throws Exception {
        String deadline = futureDeadline();
        JsonNode blockedStart = readJson(mockMvc.perform(post("/api/assistant")
                        .header(HttpHeaders.AUTHORIZATION, user1Auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"goal":"明天上午九点去北门菜鸟驿站帮我取2个快递，送到5号宿舍楼502室，预算8元"}
                                """))
                .andExpect(status().isOk())
                .andReturn());
        String blockedSession = blockedStart.path("sessionId").asText();

        mockMvc.perform(post("/api/assistant/sessions/{id}/answers", blockedSession)
                        .header(HttpHeaders.AUTHORIZATION, user1Auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"answers":[
                                  {"field":"deadline","value":"%s"},
                                  {"field":"riskDisclosureConfirmed","value":true},
                                  {"field":"shareDormRoom","value":false}
                                ]}
                                """.formatted(deadline)))
                .andExpect(status().isOk());

        JsonNode blockedConfirmCard = readJson(mockMvc.perform(
                        post("/api/assistant/sessions/{id}/select", blockedSession)
                                .header(HttpHeaders.AUTHORIZATION, user1Auth)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                        {"optionId":"now"}
                                        """))
                .andExpect(status().isOk())
                .andReturn());
        String blockedToken = blockedConfirmCard.path("card").path("token").path("value").asText();

        mockMvc.perform(post("/api/assistant/sessions/{id}/confirm", blockedSession)
                        .header(HttpHeaders.AUTHORIZATION, user1Auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"token":"%s","idempotencyKey":"k-k07-delivery"}
                                """.formatted(blockedToken)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.outcome").value("DENIED"))
                .andExpect(jsonPath("$.violations[0].ruleId").value("K07"));

        JsonNode safeStart = readJson(mockMvc.perform(post("/api/assistant")
                        .header(HttpHeaders.AUTHORIZATION, user1Auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"goal":"我脚受伤住在5号宿舍楼502室，帮我明天上午九点去北门菜鸟驿站取3个快递，预算8元，不要告诉陌生人宿舍号"}
                                """))
                .andExpect(status().isOk())
                .andReturn());
        String safeSession = safeStart.path("sessionId").asText();

        mockMvc.perform(post("/api/assistant/sessions/{id}/answers", safeSession)
                        .header(HttpHeaders.AUTHORIZATION, user1Auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"answers":[
                                  {"field":"deadline","value":"%s"},
                                  {"field":"deliveryLocation","value":"5号宿舍楼东门"},
                                  {"field":"riskDisclosureConfirmed","value":true}
                                ]}
                                """.formatted(deadline)))
                .andExpect(status().isOk());

        JsonNode safeConfirmCard = readJson(mockMvc.perform(
                        post("/api/assistant/sessions/{id}/select", safeSession)
                                .header(HttpHeaders.AUTHORIZATION, user1Auth)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                        {"optionId":"now"}
                                        """))
                .andExpect(status().isOk())
                .andReturn());
        String safeToken = safeConfirmCard.path("card").path("token").path("value").asText();

        JsonNode created = readJson(mockMvc.perform(post("/api/assistant/sessions/{id}/confirm", safeSession)
                        .header(HttpHeaders.AUTHORIZATION, user1Auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"token":"%s","idempotencyKey":"k-safe-public"}
                                """.formatted(safeToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.state").value("CREATED"))
                .andReturn());
        long taskId = created.path("taskId").asLong();
        assertThat(taskId).isPositive();

        JsonNode taskDetail = readJson(mockMvc.perform(get("/api/v1/tasks/{id}", taskId))
                .andExpect(status().isOk())
                .andReturn());
        JsonNode task = taskDetail.path("data").path("task");
        assertThat(task.path("title").asText()).doesNotContain("502");
        assertThat(task.path("description").asText()).doesNotContain("502").doesNotContain("脚受伤");
        assertThat(task.path("deliveryLocation").asText()).doesNotContain("502");

        mockMvc.perform(post("/api/assistant/sessions/{id}/select", safeSession)
                        .header(HttpHeaders.AUTHORIZATION, user1Auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"optionId":"now"}
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("ALREADY_CREATED"));
    }

    @Test
    void fourToFiveItemsCompleteFullCreateFlowWithoutClarificationLoop() throws Exception {
        JsonNode start = readJson(mockMvc.perform(post("/api/assistant")
                        .header(HttpHeaders.AUTHORIZATION, user1Auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"goal":"明天上午九点去北门菜鸟驿站帮我取5个快递，预算12元"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.state").value("PROPOSING"))
                .andExpect(jsonPath("$.card.kind").value("comparison"))
                .andReturn());
        String sessionId = start.path("sessionId").asText();

        JsonNode confirmCard = readJson(mockMvc.perform(post("/api/assistant/sessions/{id}/select", sessionId)
                        .header(HttpHeaders.AUTHORIZATION, user1Auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"optionId":"now"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.state").value("AWAITING_CONFIRMATION"))
                .andReturn());
        String token = confirmCard.path("card").path("token").path("value").asText();

        mockMvc.perform(post("/api/assistant/sessions/{id}/confirm", sessionId)
                        .header(HttpHeaders.AUTHORIZATION, user1Auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"token":"%s","idempotencyKey":"k-5-items-flow"}
                                """.formatted(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.outcome").value("OK"))
                .andExpect(jsonPath("$.state").value("CREATED"))
                .andExpect(jsonPath("$.taskId").isNumber());
    }

    private JsonNode readJson(MvcResult result) throws Exception {
        return json.readTree(result.getResponse().getContentAsString(StandardCharsets.UTF_8));
    }

    private static String futureDeadline() {
        return LocalDateTime.now().plusHours(6)
                .withSecond(0).withNano(0)
                .format(DateTimeFormatter.ISO_LOCAL_DATE_TIME);
    }
}
