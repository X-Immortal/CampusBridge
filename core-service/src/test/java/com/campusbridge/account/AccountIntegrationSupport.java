package com.campusbridge.account;

import com.campusbridge.account.channel.CodePurpose;
import com.campusbridge.account.dto.request.RegisterRequest;
import com.campusbridge.account.security.JwtTokenIssuer;
import com.campusbridge.account.service.AuthService;
import com.campusbridge.account.service.EmailCodes;
import com.campusbridge.account.service.RefreshSessions;
import com.campusbridge.common.spi.EmailSender;
import com.campusbridge.support.MySqlTestSupport;
import com.campusbridge.support.Requires;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.Cookie;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.context.event.RecordApplicationEvents;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@AutoConfigureMockMvc
@RecordApplicationEvents
@Requires.Redis
abstract class AccountIntegrationSupport extends MySqlTestSupport {
    @Autowired AuthService auth;
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @MockitoSpyBean RefreshSessions sessions;
    @MockitoSpyBean JwtTokenIssuer tokens;
    @MockitoSpyBean StringRedisTemplate redis;
    @MockitoSpyBean PasswordEncoder passwords;
    @Autowired private EmailCodes codes;
    @MockitoBean private EmailSender sender;

    UUID registerAdmin(String email) {
        UUID id = register(email);
        jdbc.update("UPDATE users SET role='ADMIN' WHERE id=?", id);
        return id;
    }

    UUID register(String email) {
        return auth.register(new RegisterRequest(email, "passwordTest1", captureCode(CodePurpose.REGISTER, null, email),
                "测试同学"));
    }

    String captureCode(CodePurpose purpose, UUID actor, String email) {
        AtomicReference<String> code = new AtomicReference<>();
        doAnswer(call -> {
            code.set(((String) call.getArgument(2)).substring(4, 10));
            return null;
        }).when(sender).send(anyString(), anyString(), anyString());
        codes.issue(purpose, actor, email, email);
        return code.get();
    }

    String authorization(String email) {
        return "Bearer " + auth.login(email, "passwordTest1").view().accessToken();
    }

    Cookie csrfCookie() throws Exception {
        return mvc.perform(get("/auth/csrf")).andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", "no-store")).andReturn().getResponse()
                .getCookie("XSRF-TOKEN");
    }

    MockHttpServletRequestBuilder tokenLogin(String email, String password) throws Exception {
        return tokenRequest("login", Map.of("email", email, "password", password));
    }

    MockHttpServletRequestBuilder tokenRequest(String operation, Map<String, String> body) throws Exception {
        return post("/auth/token/" + operation).contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(body));
    }

    int notices(UUID userId, String type) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM notifications WHERE receiver_id = ? AND type = ?",
                Integer.class, userId, type);
    }

    void expire(UUID userId) {
        jdbc.update("""
                UPDATE users SET enabled = 0, disabled_until = NOW() - INTERVAL 1 SECOND, disabled_reason = '到期测试'
                WHERE id = ?
                """, userId);
    }

    record AccountState(boolean enabled, LocalDateTime disabledUntil, String disabledReason) {
    }

    AccountState accountState(UUID userId) {
        return jdbc.queryForObject("SELECT enabled, disabled_until, disabled_reason FROM users WHERE id = ?",
                (row, index) -> new AccountState(row.getBoolean("enabled"),
                        row.getObject("disabled_until", LocalDateTime.class),
                        row.getString("disabled_reason")), userId);
    }

    void assertEnabledAndSanctionCleared(UUID userId) {
        assertThat(accountState(userId)).isEqualTo(new AccountState(true, null, null));
    }
}
