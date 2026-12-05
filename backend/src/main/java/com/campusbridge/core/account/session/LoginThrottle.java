package com.campusbridge.core.account.session;

import com.campusbridge.core.account.store.LoginAttemptStore;
import com.campusbridge.core.common.LoginRateLimitException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class LoginThrottle {
    private final LoginAttemptStore attempts;

    public void checkIp(String ip) {
        enforce(attempts.consumeSourceAttempt(ip));
    }

    public void checkAccount(String accountKey) {
        enforce(attempts.accountCooldown(accountKey));
    }

    public void failed(String accountKey) {
        enforce(attempts.recordFailure(accountKey));
    }

    public void succeeded(String accountKey) {
        attempts.clearFailures(accountKey);
    }

    private static void enforce(long seconds) {
        if (seconds > 0) {
            throw new LoginRateLimitException(seconds);
        }
    }
}
