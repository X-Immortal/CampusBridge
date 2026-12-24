package com.campusbridge.account;

import com.campusbridge.account.channel.CodePurpose;
import com.campusbridge.account.dto.request.CreateVerificationRequest;
import com.campusbridge.account.enums.UserRole;
import com.campusbridge.account.service.AccountAdminService;
import com.campusbridge.account.service.VerificationService;
import com.campusbridge.common.error.ErrorCode;
import io.lettuce.core.RedisCommandTimeoutException;
import jakarta.servlet.http.Cookie;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.QueryTimeoutException;
import org.springframework.data.redis.RedisConnectionFailureException;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;

import static com.campusbridge.support.BusinessAssertions.assertRejected;
import static com.campusbridge.support.TestImages.png;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.awaitility.Awaitility.await;
import static org.mockito.Mockito.doThrow;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@EnabledIfEnvironmentVariable(named = "CAMPUSBRIDGE_TEST_MYSQL_URL", matches = ".+")
@EnabledIfEnvironmentVariable(named = "CAMPUSBRIDGE_TEST_REDIS_PORT", matches = "[0-9]+")
class BrowserSessionIntegrationTest extends AccountIntegrationSupport {
    @Autowired private JwtEncoder encoder;
    @Autowired private JwtDecoder decoder;
    @Autowired private VerificationService verification;
    @Autowired private AccountAdminService accounts;

    @Test
    void registrationLoginRefreshReplayAndAccountDisableUseRealStores() throws Exception {
        String email = UUID.randomUUID() + "@example.test";
        String code = captureCode(CodePurpose.REGISTER, 0, email);
        String body = json.writeValueAsString(Map.of("email", email, "code", code, "password", "passwordTest1"));
        var registered = mvc.perform(post("/auth/register").contentType(MediaType.APPLICATION_JSON)
                .content(body)).andExpect(status().isCreated()).andReturn().getResponse();
        long owner = json.readTree(registered.getContentAsByteArray()).path("data").asLong();
        assertThat(owner).isPositive();
        await().atMost(Duration.ofSeconds(5)).untilAsserted(() ->
                assertThat(notices(owner, "WELCOME")).isOne());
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

    @Test
    void refreshSignsCurrentRoleAndVerificationInTheSameDeviceSession() throws Exception {
        String email = UUID.randomUUID() + "@example.test";
        long owner = register(email);
        var login = auth.login(email, "passwordTest1");
        var original = decoder.decode(login.view().accessToken());
        assertThat(original.getClaimAsBoolean("verified")).isFalse();
        assertThat(original.getClaimAsString("role")).isEqualTo("USER");
        jdbc.update("UPDATE users SET role='ADMIN' WHERE id=?", owner);
        var image = png("file", "card.png");
        long submission = verification.submitImage(owner, new CreateVerificationRequest("测试同学",
                String.valueOf(System.nanoTime()).substring(0, 10), "演示学校", null), image).id();
        verification.review(owner, submission, true, null);

        mvc.perform(post("/task-drafts").header("Authorization", "Bearer " + login.view().accessToken())
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("VERIFICATION_REQUIRED"));
        String access = auth.refresh(login.credential().cookie()).view().accessToken();
        assertRejected(ErrorCode.ACCESS_DENIED, () -> accounts.disable(owner, null, null));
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
        assertRejected(ErrorCode.AUTHENTICATION_REQUIRED,
                () -> auth.sendCode(CodePurpose.RESET_PASSWORD, 0, email, email));
        assertRejected(ErrorCode.AUTHENTICATION_REQUIRED, () -> auth.refresh(credential.cookie()));
        assertThat(sessions.active(user, credential.sid())).isFalse();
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
}
