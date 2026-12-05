package com.campusbridge.ai;

import com.campusbridge.core.integration.AuthenticatedSessionFixture;
import com.campusbridge.core.account.security.JwtTokenIssuer;
import com.campusbridge.core.account.enums.UserRole;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 真实随机端口 HTTP 集成测试：完整走通 2.0 控制器 → {@code HttpTaskCommandAdapter} → 1.0 HTTP 控制器与安全链。
 * 覆盖 P1-1（认证与跨用户隔离）、P1-2（隐私脱敏）、P1-3（终态状态机）、P2-1（方案校验）、P2-3（4～5 件建单）、P2-4（异常映射）。
 */
@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
                "spring.datasource.url=jdbc:h2:mem:campusbridge_agent_sec;MODE=MySQL;"
                        + "DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1"
        })
@ActiveProfiles("demo")
class AssistantSecurityAndFlowIntegrationTest extends AuthenticatedSessionFixture {

    @Autowired
    private TestRestTemplate restTemplate;

    @Autowired
    private ObjectMapper json;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private JwtTokenIssuer jwtUtil;

    private String user1Auth;
    private String user2Auth;
    private String unverifiedAuth;

    @BeforeEach
    void setUp() throws Exception {
        Integer count = jdbc.queryForObject("SELECT COUNT(*) FROM users WHERE id = 2", Integer.class);
        if (count == null || count == 0) {
            jdbc.update(
                    "INSERT INTO users (id, username, password_hash, email, role, enabled) "
                            + "VALUES (2, 'other_student', 'unused', 'other@example.edu.cn', 'USER', 1)");
        }
        user1Auth = loginBearer("demo_student", "password");
        unverifiedAuth = loginBearer("demo_unverified", "password");
        user2Auth = "Bearer " + jwtUtil.issueAccessToken(2L, UserRole.USER, SESSION);
    }

    @Test
    void anonymousBlockedOnProtectedEndpointsWhileReadOnlyRemainsOpen() throws Exception {
        assertThat(postJson("/api/assistant", null, null, """
                {"goal":"帮我取快递"}
                """).getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(get("/api/stream?sessionId=s-any", null).getStatusCode())
                .isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(get("/api/events", null).getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(postJson("/api/ontology/reload", null, null, "{}").getStatusCode())
                .isEqualTo(HttpStatus.UNAUTHORIZED);

        assertThat(get("/api/ontology", null).getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(postJson("/api/schema/validate", null, null, "{}").getStatusCode())
                .isEqualTo(HttpStatus.OK);
    }

    @Test
    void crossUserAccessReturns403AndDoesNotLeakEventsOrStream() throws Exception {
        String traceId = "tr-sec-" + UUID.randomUUID().toString().substring(0, 8);
        ResponseEntity<String> startRes = postJson("/api/assistant", user1Auth, traceId, """
                {"goal":"明天上午九点去北门菜鸟驿站帮我取3个快递，预算8元",
                 "context":{"requesterId":2,"viewer":"guest","traceId":"%s"}}
                """.formatted(traceId));
        assertThat(startRes.getStatusCode()).isEqualTo(HttpStatus.OK);
        JsonNode start = readJson(startRes);
        String sessionId = start.path("sessionId").asText();
        assertThat(start.path("card").path("kind").asText()).isEqualTo("comparison");

        assertError(get("/api/assistant/sessions/" + sessionId, user2Auth),
                HttpStatus.FORBIDDEN, "SESSION_FORBIDDEN");
        assertError(postJson("/api/assistant/sessions/" + sessionId + "/answers", user2Auth, null, """
                {"answers":[{"field":"rewardAmount","value":10}]}
                """), HttpStatus.FORBIDDEN, "SESSION_FORBIDDEN");
        assertError(postJson("/api/assistant/sessions/" + sessionId + "/select", user2Auth, null, """
                {"optionId":"now"}
                """), HttpStatus.FORBIDDEN, "SESSION_FORBIDDEN");
        assertError(postJson("/api/assistant/sessions/" + sessionId + "/confirm", user2Auth, null, """
                {"token":"fake","idempotencyKey":"k-other"}
                """), HttpStatus.FORBIDDEN, "SESSION_FORBIDDEN");
        assertError(postJson("/api/assistant/sessions/" + sessionId + "/cancel", user2Auth, null, "{}"),
                HttpStatus.FORBIDDEN, "SESSION_FORBIDDEN");

        HttpHeaders sseHeaders = new HttpHeaders();
        sseHeaders.set(HttpHeaders.AUTHORIZATION, user2Auth);
        sseHeaders.setAccept(List.of(MediaType.TEXT_EVENT_STREAM));
        ResponseEntity<String> streamRes = restTemplate.exchange(
                "/api/stream?sessionId=" + sessionId, HttpMethod.GET, new HttpEntity<>(sseHeaders), String.class);
        assertError(streamRes, HttpStatus.FORBIDDEN, "SESSION_FORBIDDEN");

        assertError(get("/api/events?sessionId=" + sessionId, user2Auth),
                HttpStatus.FORBIDDEN, "SESSION_FORBIDDEN");

        ResponseEntity<String> traceEventsRes = get("/api/events?traceId=" + traceId, user2Auth);
        assertThat(traceEventsRes.getStatusCode()).isEqualTo(HttpStatus.OK);
        JsonNode user2TraceEvents = readJson(traceEventsRes);
        assertThat(user2TraceEvents.isArray()).isTrue();
        assertThat(user2TraceEvents).isEmpty();

        ResponseEntity<String> recentEventsRes = get("/api/events", user2Auth);
        assertThat(recentEventsRes.getStatusCode()).isEqualTo(HttpStatus.OK);
        for (JsonNode event : readJson(recentEventsRes)) {
            assertThat(event.path("sessionId").asText()).isNotEqualTo(sessionId);
        }
    }

    @Test
    void exceptionStatusCodes400_404_409AreReturnedInsteadOf500() throws Exception {
        assertError(postJson("/api/assistant", user1Auth, null, """
                {"goal":"   "}
                """), HttpStatus.BAD_REQUEST, "GOAL_REQUIRED");
        assertError(get("/api/assistant/sessions/s-nonexistent", user1Auth),
                HttpStatus.NOT_FOUND, "SESSION_NOT_FOUND");
        assertError(get("/api/events?sessionId=s-nonexistent", user1Auth),
                HttpStatus.NOT_FOUND, "SESSION_NOT_FOUND");

        ResponseEntity<String> startRes = postJson("/api/assistant", user1Auth, null, """
                {"goal":"明天上午九点去北门菜鸟驿站帮我取3个快递，预算8元"}
                """);
        assertThat(startRes.getStatusCode()).isEqualTo(HttpStatus.OK);
        String sessionId = readJson(startRes).path("sessionId").asText();

        assertError(postJson("/api/assistant/sessions/" + sessionId + "/select", user1Auth, null, """
                {"optionId":"friend"}
                """), HttpStatus.BAD_REQUEST, "INVALID_OPTION");
        assertError(postJson("/api/assistant/sessions/" + sessionId + "/confirm", user1Auth, null, """
                {"token":"unused","idempotencyKey":"k-proposing"}
                """), HttpStatus.CONFLICT, "INVALID_SESSION_STATE");

        ResponseEntity<String> confirmCardRes = postJson(
                "/api/assistant/sessions/" + sessionId + "/select", user1Auth, null, """
                        {"optionId":"now"}
                        """);
        assertThat(confirmCardRes.getStatusCode()).isEqualTo(HttpStatus.OK);
        String token = readJson(confirmCardRes).path("card").path("token").path("value").asText();

        ResponseEntity<String> cancelRes = postJson(
                "/api/assistant/sessions/" + sessionId + "/cancel", user1Auth, null, """
                        {"reason":"改主意了"}
                        """);
        assertThat(cancelRes.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(readJson(cancelRes).path("state").asText()).isEqualTo("CANCELLED");

        assertError(postJson("/api/assistant/sessions/" + sessionId + "/confirm", user1Auth, null, """
                {"token":"%s","idempotencyKey":"k-after-cancel"}
                """.formatted(token)), HttpStatus.CONFLICT, "SESSION_CANCELLED");
    }

    @Test
    void privacyBlocksDeliveryDormRoomAndNeverLeaksRawGoalIntoPublicTask() throws Exception {
        String deadline = futureDeadline();
        ResponseEntity<String> blockedStartRes = postJson("/api/assistant", user1Auth, null, """
                {"goal":"明天上午九点去北门菜鸟驿站帮我取2个快递，送到5号宿舍楼502室，预算8元"}
                """);
        assertThat(blockedStartRes.getStatusCode()).isEqualTo(HttpStatus.OK);
        String blockedSession = readJson(blockedStartRes).path("sessionId").asText();

        assertThat(postJson("/api/assistant/sessions/" + blockedSession + "/answers", user1Auth, null, """
                {"answers":[
                  {"field":"deadline","value":"%s"},
                  {"field":"riskDisclosureConfirmed","value":true},
                  {"field":"shareDormRoom","value":false}
                ]}
                """.formatted(deadline)).getStatusCode()).isEqualTo(HttpStatus.OK);

        ResponseEntity<String> blockedSelectRes = postJson(
                "/api/assistant/sessions/" + blockedSession + "/select", user1Auth, null, """
                        {"optionId":"now"}
                        """);
        assertThat(blockedSelectRes.getStatusCode()).isEqualTo(HttpStatus.OK);
        String blockedToken = readJson(blockedSelectRes).path("card").path("token").path("value").asText();

        ResponseEntity<String> blockedConfirmRes = postJson(
                "/api/assistant/sessions/" + blockedSession + "/confirm", user1Auth, null, """
                        {"token":"%s","idempotencyKey":"k-k07-delivery"}
                        """.formatted(blockedToken));
        assertThat(blockedConfirmRes.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        JsonNode blockedConfirm = readJson(blockedConfirmRes);
        assertThat(blockedConfirm.path("outcome").asText()).isEqualTo("DENIED");
        assertThat(blockedConfirm.path("violations").get(0).path("ruleId").asText()).isEqualTo("K07");

        ResponseEntity<String> safeStartRes = postJson("/api/assistant", user1Auth, null, """
                {"goal":"我脚受伤住在5号宿舍楼502室，帮我明天上午九点去北门菜鸟驿站取3个快递，预算8元，不要告诉陌生人宿舍号"}
                """);
        assertThat(safeStartRes.getStatusCode()).isEqualTo(HttpStatus.OK);
        String safeSession = readJson(safeStartRes).path("sessionId").asText();

        assertThat(postJson("/api/assistant/sessions/" + safeSession + "/answers", user1Auth, null, """
                {"answers":[
                  {"field":"deadline","value":"%s"},
                  {"field":"deliveryLocation","value":"5号宿舍楼东门"},
                  {"field":"riskDisclosureConfirmed","value":true}
                ]}
                """.formatted(deadline)).getStatusCode()).isEqualTo(HttpStatus.OK);

        ResponseEntity<String> safeSelectRes = postJson(
                "/api/assistant/sessions/" + safeSession + "/select", user1Auth, null, """
                        {"optionId":"now"}
                        """);
        assertThat(safeSelectRes.getStatusCode()).isEqualTo(HttpStatus.OK);
        String safeToken = readJson(safeSelectRes).path("card").path("token").path("value").asText();

        ResponseEntity<String> createdRes = postJson(
                "/api/assistant/sessions/" + safeSession + "/confirm", user1Auth, "tr-http-safe", """
                        {"token":"%s","idempotencyKey":"k-safe-public"}
                        """.formatted(safeToken));
        assertThat(createdRes.getStatusCode()).isEqualTo(HttpStatus.OK);
        JsonNode created = readJson(createdRes);
        assertThat(created.path("state").asText()).isEqualTo("CREATED");
        long taskId = created.path("taskId").asLong();
        assertThat(taskId).isPositive();

        ResponseEntity<String> detailRes = get("/api/v1/tasks/" + taskId, null);
        assertThat(detailRes.getStatusCode()).isEqualTo(HttpStatus.OK);
        JsonNode task = readJson(detailRes).path("data").path("task");
        assertThat(task.path("title").asText()).doesNotContain("502");
        assertThat(task.path("description").asText()).doesNotContain("502").doesNotContain("脚受伤");
        assertThat(task.path("deliveryLocation").asText()).doesNotContain("502");

        assertError(postJson("/api/assistant/sessions/" + safeSession + "/select", user1Auth, null, """
                {"optionId":"now"}
                """), HttpStatus.CONFLICT, "ALREADY_CREATED");
    }

    @Test
    void fourToFiveItemsCompleteFullCreateFlowWithoutClarificationLoop() throws Exception {
        ResponseEntity<String> startRes = postJson("/api/assistant", user1Auth, null, """
                {"goal":"明天上午九点去北门菜鸟驿站帮我取5个快递，预算12元"}
                """);
        assertThat(startRes.getStatusCode()).isEqualTo(HttpStatus.OK);
        JsonNode start = readJson(startRes);
        assertThat(start.path("state").asText()).isEqualTo("PROPOSING");
        assertThat(start.path("card").path("kind").asText()).isEqualTo("comparison");
        String sessionId = start.path("sessionId").asText();

        ResponseEntity<String> selectRes = postJson(
                "/api/assistant/sessions/" + sessionId + "/select", user1Auth, null, """
                        {"optionId":"now"}
                        """);
        assertThat(selectRes.getStatusCode()).isEqualTo(HttpStatus.OK);
        JsonNode confirmCard = readJson(selectRes);
        assertThat(confirmCard.path("state").asText()).isEqualTo("AWAITING_CONFIRMATION");
        String token = confirmCard.path("card").path("token").path("value").asText();

        ResponseEntity<String> confirmRes = postJson(
                "/api/assistant/sessions/" + sessionId + "/confirm", user1Auth, "tr-5-items", """
                        {"token":"%s","idempotencyKey":"k-5-items-flow"}
                        """.formatted(token));
        assertThat(confirmRes.getStatusCode()).isEqualTo(HttpStatus.OK);
        JsonNode confirmBody = readJson(confirmRes);
        assertThat(confirmBody.path("outcome").asText()).isEqualTo("OK");
        assertThat(confirmBody.path("state").asText()).isEqualTo("CREATED");
        assertThat(confirmBody.path("taskId").isNumber()).isTrue();
    }

    @Test
    void unverifiedUserConfirmIsRejectedViaCoreHttpEndpoint() throws Exception {
        ResponseEntity<String> startRes = postJson("/api/assistant", unverifiedAuth, null, """
                {"goal":"明天上午九点去北门菜鸟驿站帮我取3个快递，预算8元"}
                """);
        assertThat(startRes.getStatusCode()).isEqualTo(HttpStatus.OK);
        String sessionId = readJson(startRes).path("sessionId").asText();

        ResponseEntity<String> selectRes = postJson(
                "/api/assistant/sessions/" + sessionId + "/select", unverifiedAuth, null, """
                        {"optionId":"now"}
                        """);
        assertThat(selectRes.getStatusCode()).isEqualTo(HttpStatus.OK);
        String token = readJson(selectRes).path("card").path("token").path("value").asText();

        ResponseEntity<String> confirmRes = postJson(
                "/api/assistant/sessions/" + sessionId + "/confirm", unverifiedAuth, "tr-unverified", """
                        {"token":"%s","idempotencyKey":"k-unverified-http"}
                        """.formatted(token));
        assertThat(confirmRes.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        JsonNode body = readJson(confirmRes);
        assertThat(body.path("outcome").asText()).isEqualTo("DENIED");
        assertThat(body.path("taskId").isNull()).isTrue();
        assertThat(body.path("notes").toString()).contains("业务层拒绝");
    }

    private String loginBearer(String username, String password) throws Exception {
        ResponseEntity<String> login = postJson("/api/v1/auth/login", null, null, """
                {"username":"%s","password":"%s"}
                """.formatted(username, password));
        assertThat(login.getStatusCode()).isEqualTo(HttpStatus.OK);
        String token = readJson(login).path("data").path("token").asText();
        assertThat(token).isNotBlank();
        return "Bearer " + token;
    }

    private ResponseEntity<String> get(String path, String auth) {
        HttpHeaders headers = new HttpHeaders();
        if (auth != null) {
            headers.set(HttpHeaders.AUTHORIZATION, auth);
        }
        return restTemplate.exchange(path, HttpMethod.GET, new HttpEntity<>(headers), String.class);
    }

    private ResponseEntity<String> postJson(String path, String auth, String traceId, String body) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        if (auth != null) {
            headers.set(HttpHeaders.AUTHORIZATION, auth);
        }
        if (traceId != null) {
            headers.set("X-Trace-Id", traceId);
        }
        return restTemplate.postForEntity(path, new HttpEntity<>(body, headers), String.class);
    }

    private void assertError(ResponseEntity<String> response, HttpStatus expectedStatus, String expectedCode)
            throws Exception {
        assertThat(response.getStatusCode()).isEqualTo(expectedStatus);
        assertThat(readJson(response).path("code").asText()).isEqualTo(expectedCode);
    }

    private JsonNode readJson(ResponseEntity<String> response) throws Exception {
        return json.readTree(response.getBody());
    }

    private static String futureDeadline() {
        return LocalDateTime.now().plusHours(6)
                .withSecond(0).withNano(0)
                .format(DateTimeFormatter.ISO_LOCAL_DATE_TIME);
    }
}
