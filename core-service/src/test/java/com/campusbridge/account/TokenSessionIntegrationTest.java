package com.campusbridge.account;

import com.campusbridge.account.service.AccountAdminService;
import com.campusbridge.common.event.SessionRevoked;
import com.fasterxml.jackson.databind.JsonNode;
import java.time.Duration;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@EnabledIfEnvironmentVariable(named = "CAMPUSBRIDGE_TEST_MYSQL_URL", matches = ".+")
@EnabledIfEnvironmentVariable(named = "CAMPUSBRIDGE_TEST_REDIS_PORT", matches = "[0-9]+")
class TokenSessionIntegrationTest extends AccountIntegrationSupport {
    @Autowired private JwtDecoder decoder;
    @Autowired private ApplicationEvents events;
    @Autowired private AccountAdminService accounts;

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
}
