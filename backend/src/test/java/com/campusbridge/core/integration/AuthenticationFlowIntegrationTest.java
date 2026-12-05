package com.campusbridge.core.integration;

import com.campusbridge.core.account.channel.CodePurpose;
import com.campusbridge.core.account.dto.request.CreateVerificationRequest;
import com.campusbridge.core.account.dto.request.RegisterRequest;
import com.campusbridge.core.account.service.AuthService;
import com.campusbridge.core.account.service.VerificationService;
import com.campusbridge.core.common.BusinessException;
import com.campusbridge.core.account.channel.EmailCodes;
import com.campusbridge.core.account.service.AccountAdminService;
import com.campusbridge.core.account.session.RefreshSessions;
import com.campusbridge.core.account.session.LoginThrottle;
import com.campusbridge.core.common.spi.EmailSender;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.Cookie;
import java.nio.file.Path;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.web.MockMultipartFile;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ActiveProfiles("test")
@AutoConfigureMockMvc
@EnabledIfEnvironmentVariable(named = "CAMPUSBRIDGE_TEST_MYSQL_URL", matches = ".+")
@EnabledIfEnvironmentVariable(named = "CAMPUSBRIDGE_TEST_REDIS_PORT", matches = "[0-9]+")
class AuthenticationFlowIntegrationTest {
    @TempDir static Path uploads;
    @Autowired private AuthService auth;
    @Autowired private JwtEncoder encoder;
    @Autowired private VerificationService verification;
    @Autowired private MockMvc mvc;
    @Autowired private ObjectMapper json;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private EmailCodes codes;
    @Autowired private RefreshSessions sessions;
    @Autowired private LoginThrottle throttle;
    @Autowired private AccountAdminService accounts;
    @MockitoBean private EmailSender sender;

    @DynamicPropertySource
    static void stores(DynamicPropertyRegistry config) {
        config.add("spring.datasource.driver-class-name", () -> "com.mysql.cj.jdbc.Driver");
        config.add("spring.datasource.url", () -> System.getenv("CAMPUSBRIDGE_TEST_MYSQL_URL"));
        config.add("spring.datasource.username", () -> System.getenv("CAMPUSBRIDGE_TEST_MYSQL_USER"));
        config.add("spring.datasource.password", () -> System.getenv("CAMPUSBRIDGE_TEST_MYSQL_PASSWORD"));
        config.add("campusbridge.files.root", () -> uploads.toString());
        config.add("spring.data.redis.port", () -> System.getenv("CAMPUSBRIDGE_TEST_REDIS_PORT"));
    }

    @Test
    void registrationLoginRefreshReplayAndAccountDisableUseRealStores() throws Exception {
        assertThat(jdbc.queryForObject("SELECT DATABASE()", String.class)).endsWith("_test");
        String email = UUID.randomUUID() + "@example.test";
        AtomicReference<String> code = new AtomicReference<>();
        doAnswer(call -> {
            code.set(((String) call.getArgument(2)).substring(4, 10));
            return null;
        }).when(sender).send(anyString(), anyString(), anyString());
        codes.issue(CodePurpose.REGISTER, 0, email, email);
        String body = json.writeValueAsString(Map.of("email", email, "code", code.get(), "password", "passwordTest1"));
        var registered = mvc.perform(post("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON)
                .content(body)).andExpect(status().isCreated()).andReturn().getResponse();
        long owner = json.readTree(registered.getContentAsByteArray()).path("data").asLong();
        assertThat(owner).isPositive();
        var csrf = mvc.perform(get("/api/v1/auth/csrf")).andExpect(status().isOk()).andReturn().getResponse();
        Cookie csrfCookie = csrf.getCookie("XSRF-TOKEN");
        String csrfToken = json.readTree(csrf.getContentAsByteArray()).path("data").asText();
        String login = json.writeValueAsString(Map.of("email", email, "password", "passwordTest1"));
        mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON).content(login))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("CSRF_VALIDATION_FAILED"));
        var response = mvc.perform(post("/api/v1/auth/login").cookie(csrfCookie).header("X-XSRF-TOKEN", csrfToken)
                .contentType(MediaType.APPLICATION_JSON).content(login)).andExpect(status().isOk())
                .andReturn().getResponse();
        String access = json.readTree(response.getContentAsByteArray()).path("data").path("accessToken").asText();
        Cookie refresh = response.getCookie("CB-REFRESH");
        assertThat(refresh.isHttpOnly()).isTrue();
        assertThat(refresh.getSecure()).isTrue();
        mvc.perform(get("/api/v1/users/me").header("Authorization", "Bearer " + access)).andExpect(status().isOk());
        Instant now = Instant.now();
        var claims = JwtClaimsSet.builder().subject(Long.toString(owner)).claim("role", "USER")
                .claim("sid", refresh.getValue().split("\\.")[1])
                .issuedAt(now.minusSeconds(1800)).expiresAt(now.minusSeconds(900)).build();
        String expired = encoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims))
                .getTokenValue();
        mvc.perform(get("/api/v1/users/me").header("Authorization", "Bearer " + expired))
                .andExpect(status().isUnauthorized());
        mvc.perform(post("/api/v1/auth/refresh").cookie(refresh, csrfCookie).header("X-XSRF-TOKEN", csrfToken)
                        .header("Authorization", "Bearer " + expired))
                .andExpect(status().isOk());
        mvc.perform(post("/api/v1/auth/refresh").cookie(refresh, csrfCookie).header("X-XSRF-TOKEN", csrfToken))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/users/me").header("Authorization", "Bearer " + access))
                .andExpect(status().isUnauthorized());
        var device = sessions.open(owner);
        accounts.disable(owner);
        assertThat(sessions.active(owner, device.sid())).isFalse();
    }

    @Test
    void sourceWindowRejectsTheNextRequestBeforeLoginBodyValidation() throws Exception {
        String ip = "2001:db8::" + UUID.randomUUID().toString().substring(0, 8).replaceFirst("(.{4})", "$1:");
        String secondIp = ip + ":1";
        for (int count = 1; count < 120; count++) {
            throttle.checkIp(ip);
        }
        var csrf = mvc.perform(get("/api/v1/auth/csrf")).andReturn().getResponse();
        Cookie cookie = csrf.getCookie("XSRF-TOKEN");
        String token = json.readTree(csrf.getContentAsByteArray()).path("data").asText();
        loginFrom(ip, cookie, token).andExpect(status().isBadRequest());
        loginFrom(ip, cookie, token).andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.code").value("LOGIN_RATE_LIMITED"))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.header()
                        .exists("Retry-After"));
        loginFrom(secondIp, cookie, token).andExpect(status().isBadRequest());
    }

    private ResultActions loginFrom(String ip, Cookie cookie, String token) throws Exception {
        return mvc.perform(post("/api/v1/auth/login").cookie(cookie).header("X-XSRF-TOKEN", token)
                .with(request -> {
                    request.setRemoteAddr(ip);
                    return request;
                }).contentType(MediaType.APPLICATION_JSON).content("{}"));
    }

    @Test
    void bindingAndPasswordChangesRevokeExactlyTheSpecifiedDevices() {
        String email = UUID.randomUUID() + "@example.test";
        String replacement = UUID.randomUUID() + "@example.test";
        long owner = register(email);
        var first = auth.login(email, "passwordTest1");
        var second = auth.login(email, "passwordTest1");
        String code = captureCode(CodePurpose.CHANGE_EMAIL, owner, replacement);
        auth.changeEmail(owner, replacement, code);
        assertThatThrownBy(() -> auth.login(email, "passwordTest1")).isInstanceOf(BusinessException.class);
        auth.changePassword(owner, first.credential().sid(), "passwordTest1", "nextPassword2");
        assertThat(sessions.active(owner, first.credential().sid())).isTrue();
        assertThat(sessions.active(owner, second.credential().sid())).isFalse();
        code = captureCode(CodePurpose.RESET_PASSWORD, 0, replacement);
        auth.resetPassword(replacement, code, "finalPassword3");
        assertThat(sessions.active(owner, first.credential().sid())).isFalse();
        assertThatThrownBy(() -> auth.login(replacement, "nextPassword2")).isInstanceOf(BusinessException.class);
    }

    @Test
    void concurrentApprovalOfTheSameStudentNumberAwardsOnlyOneAccount() throws Exception {
        String number = String.valueOf(System.currentTimeMillis());
        long first = register(UUID.randomUUID() + "@example.test");
        long second = register(UUID.randomUUID() + "@example.test");
        long admin = register(UUID.randomUUID() + "@example.test");
        jdbc.update("UPDATE users SET role='ADMIN' WHERE id=?", admin);
        var req = new CreateVerificationRequest();
        req.setRealName("测试同学");
        req.setStudentNumber(number);
        req.setSchool("演示学校");
        byte[] png = Base64.getDecoder().decode(
                "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8/x8AAwMCAO+aK1cAAAAASUVORK5CYII=");
        var image = new MockMultipartFile("files", "card.png", "image/png", png);
        long firstRow = verification.submitImage(first, req, List.of(image)).id();
        long secondRow = verification.submitImage(second, req, List.of(image)).id();
        assertThat(jdbc.queryForObject("SELECT student_number_cipher FROM campus_verifications WHERE id=?",
                String.class, firstRow)).doesNotContain(number);
        var pool = Executors.newFixedThreadPool(2);
        try {
            List<Callable<Boolean>> approvals = List.of(
                    () -> approve(admin, firstRow), () -> approve(admin, secondRow));
            var both = pool.invokeAll(approvals);
            assertThat(List.of(both.get(0).get(), both.get(1).get())).containsExactlyInAnyOrder(true, false);
        } finally {
            pool.shutdownNow();
        }
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM campus_verifications WHERE id IN (?,?) "
                + "AND status='VERIFIED'", Integer.class, firstRow, secondRow)).isOne();
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM credit_records WHERE user_id IN (?,?) "
                + "AND event_type='FIRST_VERIFIED'", Integer.class, first, second)).isOne();
        assertThat(verification.getMyLatest(first).studentNumber()).isEqualTo(number);
    }

    private boolean approve(long admin, long row) {
        try {
            verification.review(admin, row, true, null);
            return true;
        } catch (BusinessException conflict) {
            assertThat(conflict.getErrorCode().getHttpStatus().value()).isEqualTo(409);
            return false;
        }
    }

    private long register(String email) {
        return auth.register(new RegisterRequest(email, "passwordTest1", captureCode(CodePurpose.REGISTER, 0, email),
                "测试同学"));
    }

    private String captureCode(CodePurpose purpose, long actor, String email) {
        AtomicReference<String> code = new AtomicReference<>();
        doAnswer(call -> {
            code.set(((String) call.getArgument(2)).substring(4, 10));
            return null;
        }).when(sender).send(anyString(), anyString(), anyString());
        codes.issue(purpose, actor, email, email);
        return code.get();
    }
}
