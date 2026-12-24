package com.campusbridge.account;

import com.campusbridge.account.channel.CodePurpose;
import com.campusbridge.account.dto.request.ConfirmRegistrationRequest;
import com.campusbridge.account.session.AccountDigest;
import com.campusbridge.common.error.ErrorCode;
import java.time.Duration;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

import static com.campusbridge.support.BusinessAssertions.assertRejected;
import static com.campusbridge.support.ConcurrentActions.assertSingleWinner;
import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@EnabledIfEnvironmentVariable(named = "CAMPUSBRIDGE_TEST_MYSQL_URL", matches = ".+")
@EnabledIfEnvironmentVariable(named = "CAMPUSBRIDGE_TEST_REDIS_PORT", matches = "[0-9]+")
class RegistrationAndResetIntegrationTest extends AccountIntegrationSupport {
    @Test
    void registrationChecksTheEmailBeforeCreatingTheAccountAndAllowsNicknameCorrection() throws Exception {
        String email = UUID.randomUUID() + "@example.test";
        String code = captureCode(CodePurpose.REGISTER, 0, email);
        String wrong = code.equals("000000") ? "000001" : "000000";
        authRequest("register", Map.of("email", email, "code", code, "password", "a1" + "字".repeat(25)))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
        authRequest("register/verify-code", Map.of("email", email, "code", wrong))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_EMAIL_CODE"));
        var verified = authRequest("register/verify-code", Map.of("email", email.toUpperCase(java.util.Locale.ROOT),
                "code", code)).andExpect(status().isOk()).andExpect(header().string("Cache-Control", "no-store"));
        String token = json.readTree(verified.andReturn().getResponse().getContentAsByteArray())
                .at("/data/registrationToken").asText();
        assertThat(token).matches("[A-Za-z0-9_-]{43}");
        authRequest("register", Map.of("email", email, "code", code, "password", "passwordTest1"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_EMAIL_CODE"));
        authRequest("register/confirm", Map.of("email", email, "registrationToken", code, "password", "passwordTest1"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
        authRequest("register/confirm", Map.of("email", email, "registrationToken", token,
                "password", "passwordTest1", "nickname", "代考"))
                .andExpect(status().isUnprocessableEntity()).andExpect(jsonPath("$.code").value("CONTENT_BLOCKED"));
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM users WHERE email=?", Integer.class, email)).isZero();

        authRequest("register/confirm", Map.of("email", email, "registrationToken", token,
                "password", "a1" + "字".repeat(25)))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
        String padded = "  " + email.toUpperCase(java.util.Locale.ROOT) + "  ";
        var body = Map.of("email", padded, "registrationToken", token, "password", "passwordTest1");
        var created = authRequest("register/confirm", body).andExpect(status().isCreated());
        long owner = json.readTree(created.andReturn().getResponse().getContentAsByteArray()).path("data").asLong();
        assertThat(jdbc.queryForObject("SELECT nickname FROM user_profiles WHERE user_id=?", String.class, owner))
                .matches("同学[0-9]{6}");
        assertThat(jdbc.queryForObject("SELECT balance FROM point_accounts WHERE user_id=?", Integer.class, owner))
                .isZero();
        assertThat(redis.hasKey("cb:registration:" + AccountDigest.sha256(email))).isFalse();
        authRequest("register/confirm", body).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("EMAIL_ALREADY_EXISTS"));
        assertThat(auth.login(email, "passwordTest1")).isNotNull();
    }

    @Test
    void registrationTokenIsBoundToEmailPurposeAndExpiry() throws Exception {
        String email = UUID.randomUUID() + "@example.test";
        String token = auth.verifyRegistrationCode(email, captureCode(CodePurpose.REGISTER, 0, email));
        String key = "cb:registration:" + AccountDigest.sha256(email);
        assertTokenStored(key, token);
        String other = UUID.randomUUID() + "@example.test";
        authRequest("register/confirm", Map.of("email", other, "registrationToken", token, "password", "passwordTest1"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_REGISTRATION_TOKEN"));
        register(other);
        String reset = auth.verifyResetCode(other, captureCode(CodePurpose.RESET_PASSWORD, 0, other));
        authRequest("register/confirm", Map.of("email", email, "registrationToken", reset, "password", "passwordTest1"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_REGISTRATION_TOKEN"));
        authRequest("password/confirm", Map.of("email", other, "resetToken", token, "newPassword", "passwordTest2"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_PASSWORD_RESET_TOKEN"));
        expireToken(key);
        authRequest("register/confirm", Map.of("email", email, "registrationToken", token, "password", "passwordTest1"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_REGISTRATION_TOKEN"));
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM users WHERE email=?", Integer.class, email)).isZero();
    }

    @Test
    void concurrentRegistrationCreatesExactlyOneAccount() throws Exception {
        String email = UUID.randomUUID() + "@example.test";
        String token = auth.verifyRegistrationCode(email, captureCode(CodePurpose.REGISTER, 0, email));
        var body = new ConfirmRegistrationRequest(email, token, "passwordTest1", "测试同学");
        Runnable confirm = () -> auth.confirmRegistration(body);
        assertSingleWinner(confirm, confirm,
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
        authRequest("password/reset", Map.of("email", email, "code", code, "newPassword", "a1" + "字".repeat(25)))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
        authRequest("password/verify-code", Map.of("email", email, "code", wrong))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_EMAIL_CODE"));
        var verified = authRequest("password/verify-code", Map.of("email", email.toUpperCase(java.util.Locale.ROOT),
                "code", code)).andExpect(status().isOk()).andExpect(header().string("Cache-Control", "no-store"));
        String token = json.readTree(verified.andReturn().getResponse().getContentAsByteArray())
                .at("/data/resetToken").asText();
        assertThat(token).matches("[A-Za-z0-9_-]{43}");
        assertThat(sessions.active(owner, session.sid())).isTrue();
        authRequest("password/reset", Map.of("email", email, "code", code, "newPassword", "invalidReuse3"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_EMAIL_CODE"));
        authRequest("password/confirm", Map.of("email", email, "resetToken", code, "newPassword", "invalidReuse3"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
        authRequest("password/confirm", Map.of("email", email, "resetToken", token, "newPassword", "short"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
        String other = UUID.randomUUID() + "@example.test";
        register(other);
        authRequest("password/confirm", Map.of("email", other, "resetToken", token, "newPassword", "invalidReuse3"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_PASSWORD_RESET_TOKEN"));
        assertThat(auth.login(email, "passwordTest1")).isNotNull();
        authRequest("password/confirm", Map.of("email", email, "resetToken", token,
                "newPassword", "a1" + "字".repeat(25)))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
        String padded = "  " + email.toUpperCase(java.util.Locale.ROOT) + "  ";
        var confirm = Map.of("email", padded, "resetToken", token, "newPassword", "newPassword2");
        authRequest("password/confirm", confirm).andExpect(status().isOk());
        assertThat(sessions.active(owner, session.sid())).isFalse();
        authRequest("password/confirm", confirm).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_PASSWORD_RESET_TOKEN"));
        assertRejected(ErrorCode.INVALID_CREDENTIALS, () -> auth.login(email, "passwordTest1"));
        assertThat(auth.login(email, "newPassword2")).isNotNull();
    }

    @Test
    void expiredPasswordResetTokenRequiresFreshVerification() {
        String email = UUID.randomUUID() + "@example.test";
        long owner = register(email);
        String token = auth.verifyResetCode(email, captureCode(CodePurpose.RESET_PASSWORD, 0, email));
        String key = "cb:password-reset:" + owner;
        assertTokenStored(key, token);
        expireToken(key);
        assertRejected(ErrorCode.INVALID_PASSWORD_RESET_TOKEN,
                () -> auth.confirmPasswordReset(email, token, "newPassword2"));
        assertThat(auth.login(email, "passwordTest1")).isNotNull();
    }

    @Test
    void changingPasswordInvalidatesOutstandingResetToken() {
        String email = UUID.randomUUID() + "@example.test";
        long owner = register(email);
        var session = auth.login(email, "passwordTest1").credential();
        String token = auth.verifyResetCode(email, captureCode(CodePurpose.RESET_PASSWORD, 0, email));
        auth.changePassword(owner, session.sid(), "passwordTest1", "otherPassword2");
        assertRejected(ErrorCode.INVALID_PASSWORD_RESET_TOKEN,
                () -> auth.confirmPasswordReset(email, token, "newPassword3"));
        assertThat(auth.login(email, "otherPassword2")).isNotNull();
    }

    @Test
    void concurrentPasswordResetsCanUseTheTokenOnlyOnce() throws Exception {
        String email = UUID.randomUUID() + "@example.test";
        register(email);
        String token = auth.verifyResetCode(email, captureCode(CodePurpose.RESET_PASSWORD, 0, email));
        Runnable confirm = () -> auth.confirmPasswordReset(email, token, "newPassword2");
        assertSingleWinner(confirm, confirm, ErrorCode.INVALID_PASSWORD_RESET_TOKEN);
    }

    private void assertTokenStored(String key, String token) {
        assertThat(redis.getExpire(key)).isBetween(290L, 300L);
        assertThat(redis.opsForValue().get(key)).isNotNull().doesNotContain(token);
    }

    private void expireToken(String key) {
        assertThat(redis.expire(key, Duration.ofMillis(1))).isTrue();
        await().until(() -> !redis.hasKey(key));
    }

    private ResultActions authRequest(String path, Map<String, String> body) throws Exception {
        return mvc.perform(post("/auth/" + path).contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(body)));
    }
}
