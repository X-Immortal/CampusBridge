package com.campusbridge.account;

import com.campusbridge.account.service.LoginThrottle;
import jakarta.servlet.http.Cookie;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@EnabledIfEnvironmentVariable(named = "CAMPUSBRIDGE_TEST_MYSQL_URL", matches = ".+")
@EnabledIfEnvironmentVariable(named = "CAMPUSBRIDGE_TEST_REDIS_PORT", matches = "[0-9]+")
class LoginThrottleIntegrationTest extends AccountIntegrationSupport {
    @Autowired private LoginThrottle throttle;

    @Test
    void tokenLoginSharesTheWebIpWindowBeforeBodyValidation() throws Exception {
        String ip = ipNearLimit();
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

    @Test
    void sourceWindowRejectsTheNextRequestBeforeLoginBodyValidation() throws Exception {
        String ip = ipNearLimit();
        var csrf = mvc.perform(get("/auth/csrf")).andReturn().getResponse();
        Cookie cookie = csrf.getCookie("XSRF-TOKEN");
        String token = json.readTree(csrf.getContentAsByteArray()).path("data").asText();
        loginFrom(ip, cookie, token).andExpect(status().isBadRequest());
        loginFrom(ip, cookie, token).andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.code").value("LOGIN_RATE_LIMITED"))
                .andExpect(header().exists("Retry-After"));
        loginFrom(ip + ":1", cookie, token).andExpect(status().isBadRequest());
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

    private String ipNearLimit() {
        String ip = "2001:db8::" + UUID.randomUUID().toString().substring(0, 8).replaceFirst("(.{4})", "$1:");
        for (int count = 1; count < 120; count++) {
            throttle.checkIp(ip);
        }
        return ip;
    }

    private ResultActions loginFrom(String ip, Cookie cookie, String token) throws Exception {
        return mvc.perform(fromIp(post("/auth/login"), ip).cookie(cookie).header("X-XSRF-TOKEN", token)
                .contentType(MediaType.APPLICATION_JSON).content("{}"));
    }

    private MockHttpServletRequestBuilder fromIp(MockHttpServletRequestBuilder request, String ip) {
        return request.with(mock -> {
            mock.setRemoteAddr(ip);
            return mock;
        });
    }
}
