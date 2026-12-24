package com.campusbridge.integration;

import com.campusbridge.account.channel.CodePurpose;
import com.campusbridge.account.dto.request.ConfirmRegistrationRequest;
import com.campusbridge.account.dto.request.CreateVerificationRequest;
import com.campusbridge.account.dto.request.RegisterRequest;
import com.campusbridge.account.enums.UserRole;
import com.campusbridge.account.security.JwtTokenIssuer;
import com.campusbridge.account.service.AccountAdminService;
import com.campusbridge.account.service.AuthService;
import com.campusbridge.account.service.EmailCodes;
import com.campusbridge.account.service.LoginThrottle;
import com.campusbridge.account.service.RefreshSessions;
import com.campusbridge.account.service.UserFollowService;
import com.campusbridge.account.service.UserProfileService;
import com.campusbridge.account.service.VerificationService;
import com.campusbridge.account.session.AccountDigest;
import com.campusbridge.account.task.AccountDisableExpiryTask;
import com.campusbridge.common.error.BusinessException;
import com.campusbridge.common.error.ErrorCode;
import com.campusbridge.common.event.SessionRevoked;
import com.campusbridge.common.spi.EmailSender;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.lettuce.core.RedisCommandTimeoutException;
import jakarta.servlet.http.Cookie;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.QueryTimeoutException;
import org.springframework.data.redis.RedisConnectionFailureException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.awaitility.Awaitility.await;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ActiveProfiles("test")
@AutoConfigureMockMvc
@RecordApplicationEvents
@EnabledIfEnvironmentVariable(named = "CAMPUSBRIDGE_TEST_MYSQL_URL", matches = ".+")
@EnabledIfEnvironmentVariable(named = "CAMPUSBRIDGE_TEST_REDIS_PORT", matches = "[0-9]+")
class AuthenticationFlowIntegrationTest {
    @TempDir static Path uploads;
    @Autowired private AuthService auth;
    @Autowired private JwtEncoder encoder;
    @Autowired private JwtDecoder decoder;
    @MockitoSpyBean private JwtTokenIssuer tokens;
    @Autowired private VerificationService verification;
    @Autowired private MockMvc mvc;
    @Autowired private ApplicationEvents events;
    @Autowired private ObjectMapper json;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private EmailCodes codes;
    @MockitoSpyBean private RefreshSessions sessions;
    @MockitoSpyBean private StringRedisTemplate redis;
    @MockitoSpyBean private PasswordEncoder passwords;
    @Autowired private LoginThrottle throttle;
    @Autowired private AccountAdminService accounts;
    @Autowired private UserFollowService follows;
    @Autowired private UserProfileService profiles;
    @Autowired private AccountDisableExpiryTask expiry;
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
        var registered = mvc.perform(post("/auth/register").contentType(MediaType.APPLICATION_JSON)
                .content(body)).andExpect(status().isCreated()).andReturn().getResponse();
        long owner = json.readTree(registered.getContentAsByteArray()).path("data").asLong();
        assertThat(owner).isPositive();
        await().atMost(Duration.ofSeconds(5)).untilAsserted(() ->
                assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM notifications WHERE receiver_id=? AND type=?",
                        Integer.class, owner, "WELCOME")).isOne());
        var csrf = csrfCookie();
        String login = json.writeValueAsString(Map.of("email", email, "password", "passwordTest1"));
        mvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON).content(login))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("CSRF_VALIDATION_FAILED"));
        var response = mvc.perform(post("/auth/login").cookie(csrf).header("X-XSRF-TOKEN", csrf.getValue())
                .contentType(MediaType.APPLICATION_JSON).content(login)).andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", "no-store"))
                .andReturn().getResponse();
        var issued = json.readTree(response.getContentAsByteArray()).path("data");
        assertThat(issued.size()).isEqualTo(2);
        assertThat(issued.path("expiresIn").asLong()).isEqualTo(900);
        String access = issued.required("accessToken").asText();
        Cookie refresh = response.getCookie("CB-REFRESH");
        assertThat(response.getCookie("XSRF-TOKEN").getMaxAge()).isZero();
        assertThat(refresh.isHttpOnly()).isTrue();
        assertThat(refresh.getSecure()).isTrue();
        mvc.perform(get("/users/me").header("Authorization", "Bearer " + access)).andExpect(status().isOk());
        Instant now = Instant.now();
        var claims = JwtClaimsSet.builder().subject(Long.toString(owner)).claim("role", "USER").claim("verified", false)
                .claim("sid", refresh.getValue().split("\\.")[1])
                .issuedAt(now.minusSeconds(1800)).expiresAt(now.minusSeconds(900)).build();
        String expired = encoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims))
                .getTokenValue();
        mvc.perform(get("/users/me").header("Authorization", "Bearer " + expired))
                .andExpect(status().isUnauthorized());
        for (String path : List.of("/auth/refresh", "/auth/logout")) {
            mvc.perform(post(path).cookie(refresh)).andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value("CSRF_VALIDATION_FAILED"));
        }
        var newCsrf = csrfCookie();
        assertThat(newCsrf.getValue()).isNotEqualTo(csrf.getValue());
        mvc.perform(post("/auth/refresh").cookie(refresh, newCsrf).header("X-XSRF-TOKEN", newCsrf.getValue())
                        .header("Authorization", "Bearer " + expired))
                .andExpect(status().isOk()).andExpect(header().string("Cache-Control", "no-store"));
        mvc.perform(post("/auth/refresh").cookie(refresh, newCsrf)
                        .header("X-XSRF-TOKEN", newCsrf.getValue()))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/users/me").header("Authorization", "Bearer " + access))
                .andExpect(status().isOk());
        var device = auth.login(email, "passwordTest1");
        accounts.disable(owner, null, null);
        assertThat(sessions.active(owner, device.credential().sid())).isFalse();
        mvc.perform(get("/users/me").header("Authorization", "Bearer " + device.view().accessToken()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.id").value(owner));
        mvc.perform(get("/users/me").header("Authorization", "Bearer " + expired))
                .andExpect(status().isUnauthorized());
        mvc.perform(post("/auth/refresh").cookie(new Cookie("CB-REFRESH", device.credential().cookie()), newCsrf)
                        .header("X-XSRF-TOKEN", newCsrf.getValue()))
                .andExpect(status().isUnauthorized());
        mvc.perform(post("/auth/login").cookie(newCsrf).header("X-XSRF-TOKEN", newCsrf.getValue())
                        .contentType(MediaType.APPLICATION_JSON).content(login))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void tokenLoginAndRefreshIssueJsonCredentialsAndReplayRevokesTheSession() throws Exception {
        String email = UUID.randomUUID() + "@example.test";
        long user = register(email);
        var first = tokenData(mvc.perform(tokenLogin(email, "passwordTest1")));
        String access = first.required("accessToken").asText();
        String refresh = first.required("refreshToken").asText();
        assertThat(refresh).isNotBlank();
        assertThat(first.required("refreshExpiresIn").asLong()).isEqualTo(Duration.ofDays(7).toSeconds());
        mvc.perform(get("/users/me").header("Authorization", "Bearer " + access))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.id").value(user));

        String sid = decoder.decode(access).getClaimAsString("sid");
        String key = "cb:auth:{" + user + "}:session:" + sid;
        assertThat(redis.expire(key, Duration.ofHours(1))).isTrue();
        var rotated = tokenData(mvc.perform(tokenRequest("refresh", Map.of("refreshToken", refresh))
                .header("Authorization", "Bearer stale-access-token")));
        String replacement = rotated.required("refreshToken").asText();
        assertThat(replacement).isNotBlank().isNotEqualTo(refresh);
        assertThat(decoder.decode(rotated.required("accessToken").asText()).getClaimAsString("sid")).isEqualTo(sid);
        assertThat(rotated.required("refreshExpiresIn").asLong()).isBetween(1L, 3600L);

        assertTokenRefreshRejected(refresh);
        assertThat(events.stream(SessionRevoked.class)).containsExactly(new SessionRevoked(user, sid));
        assertTokenRefreshRejected(replacement);
    }

    @Test
    void tokenReloginReplacesOnlyTheSuppliedDeviceSession() throws Exception {
        String email = UUID.randomUUID() + "@example.test";
        register(email);
        var first = tokenData(mvc.perform(tokenLogin(email, "passwordTest1")));
        var second = tokenData(mvc.perform(tokenLogin(email, "passwordTest1")));
        String firstToken = first.required("refreshToken").asText();
        String secondToken = second.required("refreshToken").asText();
        assertThat(firstToken).isNotEqualTo(secondToken);
        var rotated = tokenData(mvc.perform(tokenRequest("refresh", Map.of("refreshToken", firstToken))));

        String old = rotated.required("refreshToken").asText();
        var replacement = tokenData(mvc.perform(tokenRequest("login",
                Map.of("email", email, "password", "passwordTest1", "refreshToken", old))));
        assertTokenRefreshRejected(old);
        tokenData(mvc.perform(tokenRequest("refresh", Map.of("refreshToken", secondToken))));
        tokenData(mvc.perform(tokenRequest("refresh",
                Map.of("refreshToken", replacement.required("refreshToken").asText()))));
    }

    @Test
    void tokenLogoutRevokesOnlyItsSessionAndToleratesMissingInvalidOrExpiredCredentials() throws Exception {
        String email = UUID.randomUUID() + "@example.test";
        long user = register(email);
        var first = tokenData(mvc.perform(tokenLogin(email, "passwordTest1")));
        var second = tokenData(mvc.perform(tokenLogin(email, "passwordTest1")));
        String refresh = first.required("refreshToken").asText();
        String sid = decoder.decode(first.required("accessToken").asText()).getClaimAsString("sid");
        assertTokenLogout(tokenRequest("logout", Map.of("refreshToken", refresh))
                .header("Authorization", "Bearer stale-access-token"));
        assertThat(events.stream(SessionRevoked.class)).containsExactly(new SessionRevoked(user, sid));
        assertTokenRefreshRejected(refresh);
        assertTokenLogout(tokenRequest("logout", Map.of("refreshToken", refresh)));
        assertTokenLogout(post("/auth/token/logout"));
        assertTokenLogout(tokenRequest("logout", Map.of()));
        assertTokenLogout(tokenRequest("logout", Map.of("refreshToken", "invalid")));
        assertTokenRefreshRejected("invalid");
        mvc.perform(tokenRequest("refresh", Map.of("refreshToken", " ")))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));

        var rotated = tokenData(mvc.perform(tokenRequest("refresh",
                Map.of("refreshToken", second.required("refreshToken").asText()))));
        String endedSid = decoder.decode(rotated.required("accessToken").asText()).getClaimAsString("sid");
        String key = "cb:auth:{" + user + "}:session:" + endedSid;
        assertThat(redis.expire(key, Duration.ofMillis(1))).isTrue();
        await().atMost(Duration.ofSeconds(2)).until(() -> Boolean.FALSE.equals(redis.hasKey(key)));
        String expired = rotated.required("refreshToken").asText();
        assertTokenRefreshRejected(expired);
        assertTokenLogout(tokenRequest("logout", Map.of("refreshToken", expired)));
    }

    @Test
    void tokenLoginAndRefreshRejectBansAndRestoreExpiredTimedBans() throws Exception {
        String email = UUID.randomUUID() + "@example.test";
        long user = register(email);
        var first = tokenData(mvc.perform(tokenLogin(email, "passwordTest1")));
        accounts.disable(user, 1, "限时封禁测试");
        mvc.perform(tokenLogin(email, "passwordTest1")).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("AUTHENTICATION_REQUIRED"));
        assertTokenRefreshRejected(first.required("refreshToken").asText());

        expire(user);
        var restored = tokenData(mvc.perform(tokenLogin(email, "passwordTest1")));
        assertEnabledAndSanctionCleared(user);

        expire(user);
        tokenData(mvc.perform(tokenRequest("refresh",
                Map.of("refreshToken", restored.required("refreshToken").asText()))));
        assertEnabledAndSanctionCleared(user);
    }

    @Test
    void tokenLoginSharesTheWebIpWindowBeforeBodyValidation() throws Exception {
        String ip = "2001:db8::" + UUID.randomUUID().toString().substring(0, 8).replaceFirst("(.{4})", "$1:");
        for (int count = 1; count < 120; count++) {
            throttle.checkIp(ip);
        }
        mvc.perform(fromIp(tokenRequest("login", Map.of()), ip)).andExpect(status().isBadRequest());
        var csrf = csrfCookie();
        loginFrom(ip, csrf, csrf.getValue()).andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.code").value("LOGIN_RATE_LIMITED"));
        mvc.perform(fromIp(tokenRequest("login", Map.of()), ip)).andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.code").value("LOGIN_RATE_LIMITED"))
                .andExpect(header().exists("Retry-After"));
        mvc.perform(fromIp(tokenRequest("login", Map.of()), ip + ":1")).andExpect(status().isBadRequest());
    }

    @Test
    void tokenLoginEnforcesAccountCooldownAcrossSourceAddresses() throws Exception {
        String email = UUID.randomUUID() + "@example.test";
        register(email);
        for (int count = 0; count < 4; count++) {
            mvc.perform(tokenLogin(email, "wrong-password")).andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.code").value("INVALID_CREDENTIALS"));
        }
        mvc.perform(tokenLogin(email, "wrong-password")).andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.code").value("LOGIN_RATE_LIMITED"))
                .andExpect(header().exists("Retry-After"));
        mvc.perform(fromIp(tokenLogin(email, "passwordTest1"), "192.0.2.1"))
                .andExpect(status().isTooManyRequests()).andExpect(jsonPath("$.code").value("LOGIN_RATE_LIMITED"));
    }

    private MockHttpServletRequestBuilder tokenLogin(String email, String password) throws Exception {
        return tokenRequest("login", Map.of("email", email, "password", password));
    }

    private MockHttpServletRequestBuilder tokenRequest(String operation, Map<String, String> body) throws Exception {
        return post("/auth/token/" + operation).contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(body));
    }

    private MockHttpServletRequestBuilder fromIp(MockHttpServletRequestBuilder request, String ip) {
        return request.with(mock -> {
            mock.setRemoteAddr(ip);
            return mock;
        });
    }

    private JsonNode tokenData(ResultActions result) throws Exception {
        var response = result.andExpect(status().isOk()).andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(header().doesNotExist("Set-Cookie"))
                .andExpect(jsonPath("$.code").value("SUCCESS"))
                .andExpect(jsonPath("$.data.expiresIn").value(900))
                .andReturn().getResponse();
        return json.readTree(response.getContentAsByteArray()).required("data");
    }

    private void assertTokenLogout(MockHttpServletRequestBuilder request) throws Exception {
        mvc.perform(request).andExpect(status().isOk()).andExpect(jsonPath("$.code").value("SUCCESS"))
                .andExpect(header().string("Cache-Control", "no-store")).andExpect(header().doesNotExist("Set-Cookie"));
    }

    private void assertTokenRefreshRejected(String token) throws Exception {
        mvc.perform(tokenRequest("refresh", Map.of("refreshToken", token))).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("AUTHENTICATION_REQUIRED"));
    }

    @Test
    void loggingInAsAnotherUserRevokesThePreviousBrowserSessionAndLogoutIsIdempotent() throws Exception {
        String firstEmail = UUID.randomUUID() + "@example.test";
        long first = register(firstEmail);
        var device = auth.login(firstEmail.toUpperCase(java.util.Locale.ROOT), "passwordTest1");
        var other = sessions.open(first);
        String secondEmail = UUID.randomUUID() + "@example.test";
        register(secondEmail);
        var csrf = csrfCookie();
        var login = mvc.perform(post("/auth/login").cookie(csrf, new Cookie("CB-REFRESH",
                        device.credential().cookie())).header("X-XSRF-TOKEN", csrf.getValue())
                        .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(
                                Map.of("email", secondEmail, "password", "passwordTest1"))))
                .andExpect(status().isOk()).andReturn().getResponse();
        assertThat(sessions.active(first, device.credential().sid())).isFalse();
        assertThat(sessions.active(first, other.sid())).isTrue();

        logout(login.getCookie("CB-REFRESH"));
        logout(login.getCookie("CB-REFRESH"));
        logout(new Cookie("CB-REFRESH", "invalid"));
        logout(null);
    }

    private void logout(Cookie refresh) throws Exception {
        var csrf = csrfCookie();
        var request = post("/auth/logout").cookie(csrf).header("X-XSRF-TOKEN", csrf.getValue());
        if (refresh != null) {
            request.cookie(refresh);
        }
        var response = mvc.perform(request).andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", "no-store")).andReturn().getResponse();
        assertThat(response.getCookie("CB-REFRESH").getMaxAge()).isZero();
        assertThat(response.getCookie("XSRF-TOKEN").getMaxAge()).isZero();
    }

    private Cookie csrfCookie() throws Exception {
        return mvc.perform(get("/auth/csrf")).andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", "no-store")).andReturn().getResponse()
                .getCookie("XSRF-TOKEN");
    }

    @Test
    void refreshSignsCurrentRoleAndVerificationInTheSameDeviceSession() throws Exception {
        String email = UUID.randomUUID() + "@example.test";
        long owner = register(email);
        var login = auth.login(email, "passwordTest1");
        var original = decoder.decode(login.view().accessToken());
        assertThat(original.getClaimAsBoolean("verified")).isFalse();
        assertThat(original.getClaimAsString("role")).isEqualTo("USER");
        jdbc.update("UPDATE users SET role='ADMIN' WHERE id=?", owner);
        var image = new MockMultipartFile("file", "card.png", "image/png", Base64.getDecoder().decode(
                "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8/x8AAwMCAO+aK1cAAAAASUVORK5CYII="));
        long submission = verification.submitImage(owner, new CreateVerificationRequest("测试同学",
                String.valueOf(System.nanoTime()).substring(0, 10), "演示学校", null), image).id();
        verification.review(owner, submission, true, null);

        mvc.perform(post("/task-drafts").header("Authorization", "Bearer " + login.view().accessToken())
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("VERIFICATION_REQUIRED"));
        String access = auth.refresh(login.credential().cookie()).view().accessToken();
        assertThatThrownBy(() -> accounts.disable(owner, null, null)).isInstanceOf(BusinessException.class);
        mvc.perform(post("/task-drafts").header("Authorization", "Bearer " + access)
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isCreated());
        var renewed = decoder.decode(access);
        assertThat(renewed.getSubject()).isEqualTo(Long.toString(owner));
        assertThat(renewed.getClaimAsBoolean("verified")).isTrue();
        assertThat(renewed.getClaimAsString("role")).isEqualTo("ADMIN");
        assertThat(renewed.getClaimAsString("sid")).isEqualTo(original.getClaimAsString("sid"));
        assertThat(Duration.between(renewed.getIssuedAt(), renewed.getExpiresAt())).isEqualTo(Duration.ofMinutes(15));
    }

    @Test
    void failedTokenPreparationLeavesRefreshCookieUsable() {
        String email = UUID.randomUUID() + "@example.test";
        long owner = register(email);
        var initial = auth.login(email, "passwordTest1").credential();
        doThrow(new IllegalStateException("Signing failed")).doCallRealMethod().when(tokens)
                .issueAccessToken(owner, UserRole.USER, false, initial.sid());
        assertThatThrownBy(() -> auth.refresh(initial.cookie())).isInstanceOf(IllegalStateException.class);
        var replacement = auth.refresh(initial.cookie());
        assertThat(replacement.credential().sid()).isEqualTo(initial.sid());
        assertThat(replacement.credential().secret()).isNotEqualTo(initial.secret());
        assertThat(replacement.view().expiresIn()).isEqualTo(900);
    }

    @Test
    void disabledAccountCannotReceiveResetCodesOrRotateExistingCookies() {
        String email = UUID.randomUUID() + "@example.test";
        long user = register(email);
        var credential = sessions.open(user);
        jdbc.update("UPDATE users SET enabled=0 WHERE id=?", user);
        assertThatThrownBy(() -> auth.sendCode(CodePurpose.RESET_PASSWORD, 0, email, email))
                .isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> auth.refresh(credential.cookie())).isInstanceOf(BusinessException.class);
        assertThat(sessions.active(user, credential.sid())).isFalse();
    }

    @Test
    void sourceWindowRejectsTheNextRequestBeforeLoginBodyValidation() throws Exception {
        String ip = "2001:db8::" + UUID.randomUUID().toString().substring(0, 8).replaceFirst("(.{4})", "$1:");
        String secondIp = ip + ":1";
        for (int count = 1; count < 120; count++) {
            throttle.checkIp(ip);
        }
        var csrf = mvc.perform(get("/auth/csrf")).andReturn().getResponse();
        Cookie cookie = csrf.getCookie("XSRF-TOKEN");
        String token = json.readTree(csrf.getContentAsByteArray()).path("data").asText();
        loginFrom(ip, cookie, token).andExpect(status().isBadRequest());
        loginFrom(ip, cookie, token).andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.code").value("LOGIN_RATE_LIMITED"))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.header()
                        .exists("Retry-After"));
        loginFrom(secondIp, cookie, token).andExpect(status().isBadRequest());
    }

    @Test
    void repeatedEmailRequestReturnsRetryAfterFromTheCooldown() throws Exception {
        String email = UUID.randomUUID() + "@example.test";
        String body = json.writeValueAsString(Map.of("email", email));
        String path = "/auth/register/send-code";

        mvc.perform(post(path).contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isOk());
        var response = mvc.perform(post(path).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.code").value("EMAIL_CODE_RATE_LIMITED"))
                .andExpect(header().exists("Retry-After")).andReturn().getResponse();
        assertThat(Integer.parseInt(response.getHeader("Retry-After"))).isBetween(1, 60);
    }

    @ParameterizedTest
    @MethodSource("redisFailures")
    void redisOutageAllowsOrdinaryBearerRequestsButRejectsNewNotificationStreams(RuntimeException failure)
            throws Exception {
        String email = UUID.randomUUID() + "@example.test";
        long user = register(email);
        var login = auth.login(email, "passwordTest1");
        String sessionKey = "cb:auth:{" + user + "}:session:" + login.credential().sid();
        doThrow(failure).when(redis).hasKey(sessionKey);
        doThrow(failure).when(redis).getExpire(sessionKey, TimeUnit.MILLISECONDS);

        String authorization = "Bearer " + login.view().accessToken();
        mvc.perform(get("/users/me").header("Authorization", authorization))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.id").value(user));
        mvc.perform(get("/notifications/stream").header("Authorization", authorization))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.code").value("AUTH_SERVICE_UNAVAILABLE"));
    }

    private static Stream<RuntimeException> redisFailures() {
        return Stream.of(new RedisConnectionFailureException("simulated disconnect"),
                new QueryTimeoutException("simulated Spring Redis timeout"),
                new RedisCommandTimeoutException("simulated Lettuce Redis timeout"));
    }

    private ResultActions loginFrom(String ip, Cookie cookie, String token) throws Exception {
        return mvc.perform(post("/auth/login").cookie(cookie).header("X-XSRF-TOKEN", token)
                .with(request -> {
                    request.setRemoteAddr(ip);
                    return request;
                }).contentType(MediaType.APPLICATION_JSON).content("{}"));
    }

    @Test
    void existingPasswordsStillWorkForBrowserAndTokenLogin() throws Exception {
        String email = UUID.randomUUID() + "@example.test";
        long owner = register(email);
        String password = "原有 password1";
        jdbc.update("UPDATE users SET password_hash=? WHERE id=?", passwords.encode(password), owner);
        var csrf = csrfCookie();
        mvc.perform(post("/auth/login").cookie(csrf).header("X-XSRF-TOKEN", csrf.getValue())
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("email", email, "password", password))))
                .andExpect(status().isOk());
        mvc.perform(tokenLogin(email, password)).andExpect(status().isOk());
    }

    @Test
    void registrationChecksTheEmailBeforeCreatingTheAccountAndAllowsNicknameCorrection() throws Exception {
        String email = UUID.randomUUID() + "@example.test";
        String code = captureCode(CodePurpose.REGISTER, 0, email);
        String wrong = code.equals("000000") ? "000001" : "000000";
        registrationRequest("", Map.of("email", email, "code", code, "password", "a1" + "字".repeat(25)))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
        registrationRequest("/verify-code", Map.of("email", email, "code", wrong))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_EMAIL_CODE"));
        var verified = registrationRequest("/verify-code", Map.of("email", email.toUpperCase(java.util.Locale.ROOT),
                "code", code)).andExpect(status().isOk()).andExpect(header().string("Cache-Control", "no-store"));
        String token = json.readTree(verified.andReturn().getResponse().getContentAsByteArray())
                .at("/data/registrationToken").asText();
        assertThat(token).matches("[A-Za-z0-9_-]{43}");
        registrationRequest("", Map.of("email", email, "code", code, "password", "passwordTest1"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_EMAIL_CODE"));
        registrationRequest("/confirm", Map.of("email", email, "registrationToken", code, "password", "passwordTest1"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
        registrationRequest("/confirm", Map.of("email", email, "registrationToken", token,
                "password", "passwordTest1", "nickname", "代考"))
                .andExpect(status().isUnprocessableEntity()).andExpect(jsonPath("$.code").value("CONTENT_BLOCKED"));
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM users WHERE email=?", Integer.class, email)).isZero();

        registrationRequest("/confirm", Map.of("email", email, "registrationToken", token,
                "password", "a1" + "字".repeat(25)))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
        String padded = "  " + email.toUpperCase(java.util.Locale.ROOT) + "  ";
        var body = Map.of("email", padded, "registrationToken", token, "password", "passwordTest1");
        var created = registrationRequest("/confirm", body).andExpect(status().isCreated());
        long owner = json.readTree(created.andReturn().getResponse().getContentAsByteArray()).path("data").asLong();
        assertThat(jdbc.queryForObject("SELECT nickname FROM user_profiles WHERE user_id=?", String.class, owner))
                .matches("同学[0-9]{6}");
        assertThat(jdbc.queryForObject("SELECT balance FROM point_accounts WHERE user_id=?", Integer.class, owner))
                .isZero();
        assertThat(redis.hasKey("cb:registration:" + AccountDigest.sha256(email))).isFalse();
        registrationRequest("/confirm", body).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("EMAIL_ALREADY_EXISTS"));
        assertThat(auth.login(email, "passwordTest1")).isNotNull();
    }

    private ResultActions registrationRequest(String suffix, Map<String, String> body) throws Exception {
        return mvc.perform(post("/auth/register" + suffix).contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(body)));
    }

    @Test
    void registrationTokenIsBoundToEmailPurposeAndExpiry() throws Exception {
        String email = UUID.randomUUID() + "@example.test";
        String token = auth.verifyRegistrationCode(email, captureCode(CodePurpose.REGISTER, 0, email));
        String key = "cb:registration:" + AccountDigest.sha256(email);
        assertThat(redis.getExpire(key)).isBetween(290L, 300L);
        assertThat(redis.opsForValue().get(key)).isNotNull().doesNotContain(token);
        String other = UUID.randomUUID() + "@example.test";
        registrationRequest("/confirm", Map.of("email", other, "registrationToken", token, "password", "passwordTest1"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_REGISTRATION_TOKEN"));
        register(other);
        String reset = auth.verifyResetCode(other, captureCode(CodePurpose.RESET_PASSWORD, 0, other));
        registrationRequest("/confirm", Map.of("email", email, "registrationToken", reset, "password", "passwordTest1"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_REGISTRATION_TOKEN"));
        passwordRequest("confirm", Map.of("email", other, "resetToken", token, "newPassword", "passwordTest2"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_PASSWORD_RESET_TOKEN"));
        assertThat(redis.expire(key, Duration.ofMillis(1))).isTrue();
        await().until(() -> !redis.hasKey(key));
        registrationRequest("/confirm", Map.of("email", email, "registrationToken", token, "password", "passwordTest1"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_REGISTRATION_TOKEN"));
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM users WHERE email=?", Integer.class, email)).isZero();
    }

    @Test
    void concurrentRegistrationCreatesExactlyOneAccount() throws Exception {
        String email = UUID.randomUUID() + "@example.test";
        String token = auth.verifyRegistrationCode(email, captureCode(CodePurpose.REGISTER, 0, email));
        var body = new ConfirmRegistrationRequest(email, token, "passwordTest1", "测试同学");
        assertOnlyOneConfirmationSucceeds(() -> auth.confirmRegistration(body),
                ErrorCode.INVALID_REGISTRATION_TOKEN, ErrorCode.EMAIL_ALREADY_EXISTS);
        assertThat(jdbc.queryForObject("""
                SELECT COUNT(*) FROM users u JOIN user_profiles p ON p.user_id=u.id
                JOIN point_accounts a ON a.user_id=u.id WHERE u.email=? AND p.nickname='测试同学'
                """, Integer.class, email)).isOne();
    }

    @Test
    void verifyingEmailConsumesOnlyTheCodeAndConfirmingResetsThePassword() throws Exception {
        String email = UUID.randomUUID() + "@example.test";
        long owner = register(email);
        var session = auth.login(email, "passwordTest1").credential();
        String code = captureCode(CodePurpose.RESET_PASSWORD, 0, email);
        String wrong = code.equals("000000") ? "000001" : "000000";
        passwordRequest("reset", Map.of("email", email, "code", code, "newPassword", "a1" + "字".repeat(25)))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
        passwordRequest("verify-code", Map.of("email", email, "code", wrong))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_EMAIL_CODE"));
        var verified = passwordRequest("verify-code", Map.of("email", email.toUpperCase(java.util.Locale.ROOT),
                "code", code)).andExpect(status().isOk()).andExpect(header().string("Cache-Control", "no-store"));
        String token = json.readTree(verified.andReturn().getResponse().getContentAsByteArray())
                .at("/data/resetToken").asText();
        assertThat(token).matches("[A-Za-z0-9_-]{43}");
        assertThat(sessions.active(owner, session.sid())).isTrue();
        passwordRequest("reset", Map.of("email", email, "code", code, "newPassword", "invalidReuse3"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_EMAIL_CODE"));
        passwordRequest("confirm", Map.of("email", email, "resetToken", code, "newPassword", "invalidReuse3"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
        passwordRequest("confirm", Map.of("email", email, "resetToken", token, "newPassword", "short"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
        String other = UUID.randomUUID() + "@example.test";
        register(other);
        passwordRequest("confirm", Map.of("email", other, "resetToken", token, "newPassword", "invalidReuse3"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_PASSWORD_RESET_TOKEN"));
        assertThat(auth.login(email, "passwordTest1")).isNotNull();
        passwordRequest("confirm", Map.of("email", email, "resetToken", token,
                "newPassword", "a1" + "字".repeat(25)))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
        String padded = "  " + email.toUpperCase(java.util.Locale.ROOT) + "  ";
        var confirm = Map.of("email", padded, "resetToken", token, "newPassword", "newPassword2");
        passwordRequest("confirm", confirm).andExpect(status().isOk());
        assertThat(sessions.active(owner, session.sid())).isFalse();
        passwordRequest("confirm", confirm).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_PASSWORD_RESET_TOKEN"));
        assertThatThrownBy(() -> auth.login(email, "passwordTest1")).isInstanceOf(BusinessException.class);
        assertThat(auth.login(email, "newPassword2")).isNotNull();
    }

    private ResultActions passwordRequest(String operation, Map<String, String> body) throws Exception {
        return mvc.perform(post("/auth/password/" + operation).contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(body)));
    }

    @Test
    void expiredPasswordResetTokenRequiresFreshVerification() {
        String email = UUID.randomUUID() + "@example.test";
        long owner = register(email);
        String token = auth.verifyResetCode(email, captureCode(CodePurpose.RESET_PASSWORD, 0, email));
        String key = "cb:password-reset:" + owner;
        assertThat(redis.getExpire(key)).isBetween(290L, 300L);
        assertThat(redis.opsForValue().get(key)).isNotNull().doesNotContain(token);
        assertThat(redis.expire(key, Duration.ofMillis(1))).isTrue();
        await().until(() -> !redis.hasKey(key));
        assertThatThrownBy(() -> auth.confirmPasswordReset(email, token, "newPassword2"))
                .isInstanceOfSatisfying(BusinessException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.INVALID_PASSWORD_RESET_TOKEN));
        assertThat(auth.login(email, "passwordTest1")).isNotNull();
    }

    @Test
    void changingPasswordInvalidatesOutstandingResetToken() {
        String email = UUID.randomUUID() + "@example.test";
        long owner = register(email);
        var session = auth.login(email, "passwordTest1").credential();
        String token = auth.verifyResetCode(email, captureCode(CodePurpose.RESET_PASSWORD, 0, email));
        auth.changePassword(owner, session.sid(), "passwordTest1", "otherPassword2");
        assertThatThrownBy(() -> auth.confirmPasswordReset(email, token, "newPassword3"))
                .isInstanceOfSatisfying(BusinessException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.INVALID_PASSWORD_RESET_TOKEN));
        assertThat(auth.login(email, "otherPassword2")).isNotNull();
    }

    @Test
    void concurrentPasswordResetsCanUseTheTokenOnlyOnce() throws Exception {
        String email = UUID.randomUUID() + "@example.test";
        register(email);
        String token = auth.verifyResetCode(email, captureCode(CodePurpose.RESET_PASSWORD, 0, email));
        assertOnlyOneConfirmationSucceeds(() -> auth.confirmPasswordReset(email, token, "newPassword2"),
                ErrorCode.INVALID_PASSWORD_RESET_TOKEN);
    }

    private void assertOnlyOneConfirmationSucceeds(Runnable action, ErrorCode... rejections) throws Exception {
        var start = new CountDownLatch(1);
        Callable<Boolean> confirm = () -> {
            start.await();
            try {
                action.run();
                return true;
            } catch (BusinessException ex) {
                assertThat(ex.getErrorCode()).isIn((Object[]) rejections);
                return false;
            }
        };
        var pool = Executors.newFixedThreadPool(2);
        try {
            var first = pool.submit(confirm);
            var second = pool.submit(confirm);
            start.countDown();
            assertThat(List.of(first.get(8, TimeUnit.SECONDS), second.get(8, TimeUnit.SECONDS)))
                    .containsExactlyInAnyOrder(true, false);
        } finally {
            pool.shutdownNow();
        }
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
        for (int attempts = 0; attempts < 5; attempts++) {
            assertThatThrownBy(() -> auth.login(replacement, "incorrect")).isInstanceOf(BusinessException.class);
        }
        assertThatThrownBy(() -> throttle.checkAccount(Long.toString(owner))).isInstanceOf(BusinessException.class);
        auth.resetPassword(" " + replacement.toUpperCase(java.util.Locale.ROOT) + " ", code, "finalPassword3");
        throttle.checkAccount(Long.toString(owner));
        assertThat(sessions.active(owner, first.credential().sid())).isFalse();
        assertThatThrownBy(() -> auth.login(replacement, "nextPassword2")).isInstanceOf(BusinessException.class);
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void accountChangeDuringLoginPreservesThePreviousBrowserSession(boolean resetPassword) throws Exception {
        String previousEmail = UUID.randomUUID() + "@example.test";
        register(previousEmail);
        var previous = auth.login(previousEmail, "passwordTest1").credential();
        String email = UUID.randomUUID() + "@example.test";
        long owner = register(email);
        String code = resetPassword ? captureCode(CodePurpose.RESET_PASSWORD, 0, email) : null;
        var verifiedPassword = new CountDownLatch(1);
        var continueLogin = new CountDownLatch(1);
        doAnswer(call -> {
            boolean matched = (boolean) call.callRealMethod();
            verifiedPassword.countDown();
            if (!continueLogin.await(8, TimeUnit.SECONDS)) {
                throw new IllegalStateException("Timed out waiting for the account update");
            }
            return matched;
        }).when(passwords).matches(eq("passwordTest1"), anyString());
        var pool = Executors.newSingleThreadExecutor();
        try {
            var login = pool.submit(() -> auth.login(email, "passwordTest1", previous.cookie()));
            assertThat(verifiedPassword.await(8, TimeUnit.SECONDS)).isTrue();
            if (resetPassword) {
                auth.resetPassword(email, code, "replacement9");
            } else {
                accounts.disable(owner, null, null);
            }
            continueLogin.countDown();
            assertThatThrownBy(() -> login.get(8, TimeUnit.SECONDS)).isInstanceOf(ExecutionException.class)
                    .hasCauseInstanceOf(BusinessException.class);
            verify(sessions, never()).open(any(RefreshSessions.Credential.class), eq(previous.cookie()));
            assertThat(sessions.validate(previous.cookie()).sid()).isEqualTo(previous.sid());
        } finally {
            continueLogin.countDown();
            pool.shutdownNow();
        }
    }

    @Test
    void disablingAnAccountRevokesALoginThatWasAlreadyIssuingItsSession() throws Exception {
        String email = UUID.randomUUID() + "@example.test";
        long user = register(email);
        var issuingToken = new CountDownLatch(1);
        var finishIssuance = new CountDownLatch(1);
        doAnswer(call -> {
            issuingToken.countDown();
            if (!finishIssuance.await(8, TimeUnit.SECONDS)) {
                throw new IllegalStateException("Timed out waiting to issue the session");
            }
            return call.callRealMethod();
        }).when(tokens).issueAccessToken(eq(user), eq(UserRole.USER), eq(false), anyString());
        var pool = Executors.newFixedThreadPool(2);
        try {
            var login = pool.submit(() -> auth.login(email, "passwordTest1"));
            assertThat(issuingToken.await(8, TimeUnit.SECONDS)).isTrue();
            var disabling = new CountDownLatch(1);
            var disable = pool.submit(() -> {
                disabling.countDown();
                accounts.disable(user, null, null);
            });
            assertThat(disabling.await(8, TimeUnit.SECONDS)).isTrue();
            assertThatThrownBy(() -> disable.get(300, TimeUnit.MILLISECONDS))
                    .isInstanceOf(java.util.concurrent.TimeoutException.class);
            finishIssuance.countDown();
            var credential = login.get(8, TimeUnit.SECONDS).credential();
            disable.get(8, TimeUnit.SECONDS);
            assertThat(sessions.active(user, credential.sid())).isFalse();
        } finally {
            finishIssuance.countDown();
            pool.shutdownNow();
        }
    }

    @Test
    void cancellationOnlyRemovesThePendingVerificationSeenByItsOwner() throws Exception {
        String email = UUID.randomUUID() + "@example.test";
        long student = register(email);
        String session = authorization(email);
        var request = new CreateVerificationRequest("测试同学", "12345678", "演示学校", null);
        long first = verification.submitImage(student, request, testImage()).id();
        String route = "/verifications/current";
        mvc.perform(delete(route).param("verificationId", Long.toString(first)).header("Authorization", session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.cancelled").value(true))
                .andExpect(jsonPath("$.data.id").value(first));
        assertThat(verification.getMyLatest(student)).isNull();

        long replacement = verification.submitImage(student, request, testImage()).id();
        mvc.perform(delete(route).param("verificationId", Long.toString(first)).header("Authorization", session))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("VERIFICATION_CANCELLATION_NOT_ALLOWED"));

        String other = UUID.randomUUID() + "@example.test";
        register(other);
        mvc.perform(delete(route).param("verificationId", Long.toString(replacement))
                        .header("Authorization", authorization(other)))
                .andExpect(status().isConflict());
        mvc.perform(get("/verifications").header("Authorization", session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(replacement))
                .andExpect(jsonPath("$.data.status").value("PENDING"));
    }

    @Test
    void concurrentApprovalOfTheSameStudentNumberAwardsOnlyOneAccount() throws Exception {
        String number = String.valueOf(System.currentTimeMillis());
        long first = register(UUID.randomUUID() + "@example.test");
        long second = register(UUID.randomUUID() + "@example.test");
        long admin = register(UUID.randomUUID() + "@example.test");
        jdbc.update("UPDATE users SET role='ADMIN' WHERE id=?", admin);
        var req = new CreateVerificationRequest("测试同学", number, "演示学校", null);
        byte[] png = Base64.getDecoder().decode(
                "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8/x8AAwMCAO+aK1cAAAAASUVORK5CYII=");
        var image = new MockMultipartFile("file", "card.png", "image/png", png);
        long firstRow = verification.submitImage(first, req, image).id();
        long secondRow = verification.submitImage(second, req, image).id();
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
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM point_transactions WHERE user_id IN (?,?) "
                + "AND type='INITIAL_VERIFICATION'", Integer.class, first, second)).isOne();
        assertThat(verification.getMyLatest(first).studentNumber()).isEqualTo(number);
    }

    @Test
    void concurrentFollowNotifiesOnceAndMutualFollowDisappearsWhenEitherSideBlocks() throws Exception {
        String firstEmail = UUID.randomUUID() + "@example.test";
        long first = register(firstEmail);
        long second = register(UUID.randomUUID() + "@example.test");
        String firstSession = authorization(firstEmail);
        String route = "/users/" + second;
        String avatar = profiles.updateAvatar(second, testImage());
        mvc.perform(post("/users/" + first + "/follow").header("Authorization", firstSession))
                .andExpect(status().isBadRequest());

        var workers = Executors.newFixedThreadPool(2);
        try {
            var start = new CountDownLatch(1);
            Callable<Void> follow = () -> {
                assertThat(start.await(5, TimeUnit.SECONDS)).isTrue();
                follows.follow(first, second);
                return null;
            };
            var one = workers.submit(follow);
            var two = workers.submit(follow);
            start.countDown();
            one.get(5, TimeUnit.SECONDS);
            two.get(5, TimeUnit.SECONDS);
        } finally {
            workers.shutdownNow();
        }
        await().atMost(Duration.ofSeconds(5)).untilAsserted(() -> assertThat(jdbc.queryForObject("""
                SELECT COUNT(*) FROM notifications WHERE receiver_id = ? AND type = 'USER_FOLLOWED'
                    AND related_type = 'USER' AND related_id = ?
                """, Integer.class, second, first)).isOne());
        assertThat(jdbc.queryForObject("""
                SELECT COUNT(*) FROM user_follows WHERE follower_id = ? AND followee_id = ?
                """, Integer.class, first, second)).isOne();
        mvc.perform(get(route + "/followers"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items[0].userId").value(first))
                .andExpect(jsonPath("$.data.items[0].mutualFollow").value(false));
        mvc.perform(get(route + "/profile"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.followerCount").value(1))
                .andExpect(jsonPath("$.data.followedByCurrentUser").value(false));

        follows.follow(second, first);
        mvc.perform(get(route + "/following"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items[0].nickname").value("测试同学"))
                .andExpect(jsonPath("$.data.items[0].mutualFollow").value(true))
                .andExpect(jsonPath("$.data.items[0].followedAt").exists());
        mvc.perform(get(route + "/profile").header("Authorization", firstSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.followingCount").value(1))
                .andExpect(jsonPath("$.data.followedByCurrentUser").value(true))
                .andExpect(jsonPath("$.data.mutualFollow").value(true));
        mvc.perform(get("/users/" + first + "/profile").header("Authorization", firstSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.followedByCurrentUser").value(false))
                .andExpect(jsonPath("$.data.mutualFollow").value(false));

        mvc.perform(post("/blocks/" + second).header("Authorization", firstSession)).andExpect(status().isOk());
        assertThat(follows.following(first, 1, 20).items()).isEmpty();
        assertThat(follows.followers(first, 1, 20).items()).isEmpty();
        mvc.perform(get("/blocks").header("Authorization", firstSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].blockedNickname").value("测试同学"))
                .andExpect(jsonPath("$.data[0].blockedAvatarUrl").value(avatar));
        mvc.perform(delete(route + "/follow").header("Authorization", firstSession)).andExpect(status().isNoContent());
        mvc.perform(get("/users/9223372036854775807/followers")).andExpect(status().isNotFound());
    }

    @Test
    void nicknameSearchRanksExactMatchesBeforePaginating() throws Exception {
        String email = UUID.randomUUID() + "@example.test";
        long partial = register(email);
        long exact = register(UUID.randomUUID() + "@example.test");
        jdbc.update("UPDATE user_profiles SET nickname = 'A校园书友' WHERE user_id = ?", partial);
        jdbc.update("UPDATE user_profiles SET nickname = '校园书友', college = '文学院', bio = '一起读小说' "
                + "WHERE user_id = ?", exact);
        String token = authorization(email);

        mvc.perform(post("/users/" + exact + "/follow").header("Authorization", token)).andExpect(status().isOk());
        mvc.perform(get("/users/search").param("keyword", " 校园书友 ").param("size", "1")
                        .header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(2))
                .andExpect(jsonPath("$.data.items[0].userId").value(exact))
                .andExpect(jsonPath("$.data.items[0].college").value("文学院"))
                .andExpect(jsonPath("$.data.items[0].bio").value("一起读小说"))
                .andExpect(jsonPath("$.data.items[0].followedByCurrentUser").value(true));
        mvc.perform(get("/users/search").param("keyword", "一起读小说").header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(0));
        mvc.perform(delete("/users/" + exact + "/follow").header("Authorization", token))
                .andExpect(status().isNoContent());
        mvc.perform(get("/users/search").param("keyword", "校园书友").header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items[0].followedByCurrentUser").value(false));
        mvc.perform(get("/users/search").param("keyword", "校园书友").param("size", "1").param("page", "2")
                        .header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items[0].userId").value(partial));
    }

    @Test
    void adminAccountFiltersAndTimedDisableRestoreStateWithoutRestoringRevokedSessions() throws Exception {
        String email = UUID.randomUUID() + "@example.test";
        long owner = register(email);
        String adminEmail = UUID.randomUUID() + "@example.test";
        long admin = register(adminEmail);
        jdbc.update("UPDATE users SET role = 'ADMIN' WHERE id = ?", admin);
        String adminSession = authorization(adminEmail);
        var ownerSession = auth.login(email, "passwordTest1");
        var otherDevice = auth.login(email, "passwordTest1");
        String actor = "Bearer " + ownerSession.view().accessToken();
        String endpoint = "/admin/users/" + owner;
        mvc.perform(get("/admin/users").header("Authorization", actor)).andExpect(status().isForbidden());
        mvc.perform(post(endpoint + "/disable").header("Authorization", adminSession)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"days\":0}"))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/admin/users/" + admin + "/disable").header("Authorization", adminSession)
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isForbidden());
        mvc.perform(post(endpoint + "/disable").header("Authorization", adminSession)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"days\":2,\"reason\":\"  测试封禁　\"}"))
                .andExpect(status().isOk());
        assertThat(sessions.active(owner, ownerSession.credential().sid())).isFalse();
        assertThat(sessions.active(owner, otherDevice.credential().sid())).isFalse();
        assertThatThrownBy(() -> auth.login(email, "passwordTest1")).isInstanceOf(BusinessException.class);
        await().atMost(Duration.ofSeconds(5)).untilAsserted(() ->
                assertThat(notices(owner, "ACCOUNT_DISABLED")).isOne());
        mvc.perform(get("/admin/users").param("keyword", " " + email + " ").param("enabled", "false")
                        .param("verified", "false").header("Authorization", adminSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items[0].email").value(email))
                .andExpect(jsonPath("$.data.items[0].creditScore").doesNotExist())
                .andExpect(jsonPath("$.data.items[0].disabledUntil").exists())
                .andExpect(jsonPath("$.data.items[0].disabledReason").value("测试封禁"));

        mvc.perform(get("/users/search")).andExpect(status().isUnauthorized());
        jdbc.update("UPDATE user_profiles SET nickname = '定时封禁测试同学' WHERE user_id = ?", owner);
        mvc.perform(get("/users/search").param("keyword", "　定时封禁测试 ").header("Authorization", adminSession))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.total").value(0));
        expire(owner);
        assertThat(auth.login(email, "passwordTest1")).isNotNull();
        assertEnabledAndSanctionCleared(owner);
        assertThatThrownBy(() -> auth.refresh(ownerSession.credential().cookie()))
                .isInstanceOf(BusinessException.class);
        mvc.perform(get("/users/search").param("keyword", "　定时封禁测试 ").header("Authorization", adminSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items[0].userId").value(owner))
                .andExpect(jsonPath("$.data.items[0].email").doesNotHaveJsonPath())
                .andExpect(jsonPath("$.data.items[0].studentNumber").doesNotHaveJsonPath());

        var existing = sessions.open(owner);
        expire(owner);
        assertThat(auth.refresh(existing.cookie())).isNotNull();
        assertEnabledAndSanctionCleared(owner);
        expire(owner);
        mvc.perform(get("/admin/users").param("keyword", " " + email + " ").param("enabled", "false")
                        .header("Authorization", adminSession))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.total").value(1))
                .andExpect(jsonPath("$.data.items[0].disabledReason").value("到期测试"));
        expiry.restoreExpiredAccounts();
        assertEnabledAndSanctionCleared(owner);
        mvc.perform(post(endpoint + "/disable").header("Authorization", adminSession)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"reason\":\" 　\"}"))
                .andExpect(status().isOk());
        assertThat(jdbc.queryForObject("SELECT disabled_reason FROM users WHERE id = ?", String.class, owner))
                .isNull();
        assertThat(jdbc.queryForObject("SELECT enabled FROM users WHERE id = ?", Integer.class, owner)).isZero();
        for (int attempt = 0; attempt < 2; attempt++) {
            mvc.perform(post(endpoint + "/enable").header("Authorization", adminSession)).andExpect(status().isOk());
        }
        assertEnabledAndSanctionCleared(owner);
        await().atMost(Duration.ofSeconds(5)).untilAsserted(() ->
                assertThat(notices(owner, "ACCOUNT_ENABLED")).isOne());
    }

    @Test
    @Transactional
    void sanctionsOnlyExtendTheCurrentBanUntilExplicitlyLifted() {
        long id = register(UUID.randomUUID() + "@example.test");
        String state = "SELECT enabled, disabled_until, disabled_reason FROM users WHERE id = ?";
        accounts.disable(id, 7, "首次封禁");
        var initial = jdbc.queryForMap(state, id);
        accounts.disable(id, 1, "较短处分");
        assertThat(jdbc.queryForMap(state, id)).isEqualTo(initial);
        accounts.disable(id, 14, "延长封禁");
        assertThat(jdbc.queryForObject("""
                SELECT disabled_until > NOW() + INTERVAL 13 DAY AND disabled_reason = '延长封禁'
                FROM users WHERE id = ?
                """, Boolean.class, id)).isTrue();
        accounts.disable(id, null, "永久封禁");
        accounts.disable(id, 30, "限时封禁");
        assertThat(jdbc.queryForMap(state, id)).containsEntry("disabled_until", null)
                .containsEntry("disabled_reason", "永久封禁");
        accounts.enable(id);
        assertEnabledAndSanctionCleared(id);
    }

    @Test
    @Transactional
    void expiryScanRestoresOnlyExpiredTimedBans() {
        long expired = register(UUID.randomUUID() + "@example.test");
        long active = register(UUID.randomUUID() + "@example.test");
        long permanent = register(UUID.randomUUID() + "@example.test");

        accounts.disable(expired, 1, "到期限时封禁");
        accounts.disable(active, 3, "未到期限时封禁");
        accounts.disable(permanent, null, "永久封禁");
        expire(expired);
        assertThat(jdbc.queryForObject("""
                SELECT enabled = 0 AND disabled_until <= NOW() AND disabled_reason IS NOT NULL
                FROM users WHERE id = ?
                """, Boolean.class, expired)).isTrue();
        var activeBan = jdbc.queryForMap("SELECT enabled, disabled_until, disabled_reason FROM users WHERE id = ?",
                active);
        var permanentBan = jdbc.queryForMap(
                "SELECT enabled, disabled_until, disabled_reason FROM users WHERE id = ?", permanent);

        expiry.restoreExpiredAccounts();
        expiry.restoreExpiredAccounts();

        assertEnabledAndSanctionCleared(expired);
        assertThat(jdbc.queryForMap("SELECT enabled, disabled_until, disabled_reason FROM users WHERE id = ?", active))
                .isEqualTo(activeBan);
        assertThat(jdbc.queryForMap("SELECT enabled, disabled_until, disabled_reason FROM users WHERE id = ?",
                permanent)).isEqualTo(permanentBan);
    }

    @Test
    void verificationHistoryFiltersByStateSchoolDepartmentAndNickname() throws Exception {
        String adminEmail = UUID.randomUUID() + "@example.test";
        long admin = register(adminEmail);
        jdbc.update("UPDATE users SET role = 'ADMIN' WHERE id = ?", admin);
        String adminSession = authorization(adminEmail);
        long student = register(UUID.randomUUID() + "@example.test");
        String keyword = "审核" + UUID.randomUUID().toString().substring(0, 8);
        jdbc.update("UPDATE user_profiles SET nickname = ? WHERE user_id = ?", keyword, student);
        String studentNumber = Long.toString(System.currentTimeMillis());
        long review = verification.submitImage(student, new CreateVerificationRequest(
                "测试同学", studentNumber, keyword + "大学", keyword + "学院"), testImage()).id();
        verification.review(admin, review, false, "证明材料不清晰");
        String route = "/admin/verifications";
        for (String match : List.of(keyword, keyword + "大学", keyword + "学院")) {
            mvc.perform(get(route).param("keyword", " " + match + "　").param("status", "REJECTED")
                            .header("Authorization", adminSession))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.total").value(1))
                    .andExpect(jsonPath("$.data.items[0].id").value(review))
                    .andExpect(jsonPath("$.data.items[0].reviewerId").value(admin))
                    .andExpect(jsonPath("$.data.items[0].reviewedAt").exists())
                    .andExpect(jsonPath("$.data.items[0].rejectReason").value("证明材料不清晰"));
        }
        mvc.perform(get(route).param("keyword", keyword).param("status", "PENDING")
                        .header("Authorization", adminSession))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.total").value(0));
    }

    private String authorization(String email) {
        return "Bearer " + auth.login(email, "passwordTest1").view().accessToken();
    }

    private int notices(long userId, String type) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM notifications WHERE receiver_id = ? AND type = ?",
                Integer.class, userId, type);
    }

    private void expire(long userId) {
        jdbc.update("""
                UPDATE users SET enabled = 0, disabled_until = NOW() - INTERVAL 1 SECOND, disabled_reason = '到期测试'
                WHERE id = ?
                """, userId);
    }

    private void assertEnabledAndSanctionCleared(long userId) {
        assertThat(jdbc.queryForObject("""
                SELECT enabled = 1 AND disabled_until IS NULL AND disabled_reason IS NULL
                FROM users WHERE id = ?
                """, Boolean.class, userId)).isTrue();
    }

    private MockMultipartFile testImage() {
        byte[] png = Base64.getDecoder().decode(
                "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8/x8AAwMCAO+aK1cAAAAASUVORK5CYII=");
        return new MockMultipartFile("file", "avatar.png", "image/png", png);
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
