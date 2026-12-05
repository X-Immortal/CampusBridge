package com.campusbridge.core.account.service.impl;

import com.campusbridge.core.account.service.LoginThrottle;
import com.campusbridge.core.account.store.LoginAttemptStore;
import com.campusbridge.core.common.LoginRateLimitException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class LoginThrottleImpl implements LoginThrottle {
    private final LoginAttemptStore attempts;

    @Override
    public void checkIp(String ip) {
        enforce(attempts.consumeSourceAttempt(ip));
    }

    @Override
    public void checkAccount(String accountKey) {
        enforce(attempts.accountCooldown(accountKey));
    }

    @Override
    public void failed(String accountKey) {
        enforce(attempts.recordFailure(accountKey));
    }

    @Override
    public void succeeded(String accountKey) {
        attempts.clearFailures(accountKey);
    }

    private static void enforce(long seconds) {
        if (seconds > 0) {
            throw new LoginRateLimitException(seconds);
        }
    }
}
