package com.campusbridge.account;

import com.campusbridge.account.channel.CodePurpose;
import com.campusbridge.account.enums.UserRole;
import com.campusbridge.account.service.AccountAdminService;
import com.campusbridge.account.service.LoginThrottle;
import com.campusbridge.account.service.RefreshSessions;
import com.campusbridge.common.error.BusinessException;
import com.campusbridge.common.error.ErrorCode;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;

import static com.campusbridge.support.BusinessAssertions.assertRejected;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@EnabledIfEnvironmentVariable(named = "CAMPUSBRIDGE_TEST_MYSQL_URL", matches = ".+")
@EnabledIfEnvironmentVariable(named = "CAMPUSBRIDGE_TEST_REDIS_PORT", matches = "[0-9]+")
class AccountSessionRevocationIntegrationTest extends AccountIntegrationSupport {
    @Autowired private LoginThrottle throttle;
    @Autowired private AccountAdminService accounts;

    @Test
    void bindingAndPasswordChangesRevokeExactlyTheSpecifiedDevices() {
        String email = UUID.randomUUID() + "@example.test";
        String replacement = UUID.randomUUID() + "@example.test";
        long owner = register(email);
        var first = auth.login(email, "passwordTest1");
        var second = auth.login(email, "passwordTest1");
        String code = captureCode(CodePurpose.CHANGE_EMAIL, owner, replacement);
        auth.changeEmail(owner, replacement, code);
        assertRejected(ErrorCode.INVALID_CREDENTIALS, () -> auth.login(email, "passwordTest1"));
        auth.changePassword(owner, first.credential().sid(), "passwordTest1", "nextPassword2");
        assertThat(sessions.active(owner, first.credential().sid())).isTrue();
        assertThat(sessions.active(owner, second.credential().sid())).isFalse();
        code = captureCode(CodePurpose.RESET_PASSWORD, 0, replacement);
        for (int attempts = 0; attempts < 4; attempts++) {
            assertRejected(ErrorCode.INVALID_CREDENTIALS, () -> auth.login(replacement, "incorrect"));
        }
        assertRejected(ErrorCode.LOGIN_RATE_LIMITED, () -> auth.login(replacement, "incorrect"));
        assertRejected(ErrorCode.LOGIN_RATE_LIMITED, () -> throttle.checkAccount(Long.toString(owner)));
        auth.resetPassword(" " + replacement.toUpperCase(java.util.Locale.ROOT) + " ", code, "finalPassword3");
        throttle.checkAccount(Long.toString(owner));
        assertThat(sessions.active(owner, first.credential().sid())).isFalse();
        assertRejected(ErrorCode.INVALID_CREDENTIALS, () -> auth.login(replacement, "nextPassword2"));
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
}
