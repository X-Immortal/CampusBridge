package com.campusbridge.core.account.store.impl;

import com.campusbridge.core.account.session.AccountDigest;
import com.campusbridge.core.account.store.LoginAttemptStore;
import com.campusbridge.core.common.store.AuthRedis;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class LoginAttemptStoreImpl implements LoginAttemptStore {
    private static final DefaultRedisScript<Long> SOURCE_WINDOW = AuthRedis.script("login-source-window", Long.class);
    private static final DefaultRedisScript<Long> ACCOUNT_COOLDOWN =
            AuthRedis.script("login-account-cooldown", Long.class);
    private static final DefaultRedisScript<Long> FAILED = AuthRedis.script("login-account-failure", Long.class);
    private final StringRedisTemplate redis;

    @Override
    public long consumeSourceAttempt(String ip) {
        String key = "cb:login:ip:" + AccountDigest.sha256(ip);
        return AuthRedis.execute(() -> redis.execute(SOURCE_WINDOW, List.of(key)));
    }

    @Override
    public long accountCooldown(String accountKey) {
        return AuthRedis.execute(() -> redis.execute(ACCOUNT_COOLDOWN, List.of(block(accountKey))));
    }

    @Override
    public long recordFailure(String accountKey) {
        return AuthRedis.execute(() -> redis.execute(FAILED, List.of(failures(accountKey), block(accountKey))));
    }

    @Override
    public void clearFailures(String accountKey) {
        AuthRedis.execute(() -> redis.delete(List.of(failures(accountKey), block(accountKey))));
    }

    private static String failures(String accountKey) {
        return "cb:login:fail:" + accountKey;
    }

    private static String block(String accountKey) {
        return "cb:login:block:" + accountKey;
    }
}
