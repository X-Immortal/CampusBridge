package com.campusbridge.core.account.store.impl;

import com.campusbridge.core.account.session.AccountDigest;
import com.campusbridge.core.account.store.LoginAttemptStore;
import com.campusbridge.core.common.RedisCommand;
import java.util.List;
import java.util.concurrent.TimeUnit;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class LoginAttemptStoreImpl implements LoginAttemptStore {
    private static final RedisScript<Long> SOURCE_WINDOW = RedisScript.of(
            new ClassPathResource("redis/login-source-window.lua"), Long.class);
    private static final RedisScript<Long> FAILED = RedisScript.of(
            new ClassPathResource("redis/login-account-failure.lua"), Long.class);
    private final StringRedisTemplate redis;

    @Override
    public long consumeSourceAttempt(String ip) {
        String key = "cb:login:ip:" + AccountDigest.sha256(ip);
        return RedisCommand.execute(() -> redis.execute(SOURCE_WINDOW, List.of(key)));
    }

    @Override
    public long accountCooldown(String accountKey) {
        long millis = RedisCommand.execute(() -> redis.getExpire(block(accountKey), TimeUnit.MILLISECONDS));
        return (Math.max(0, millis) + 999) / 1000;
    }

    @Override
    public long recordFailure(String accountKey) {
        return RedisCommand.execute(() -> redis.execute(FAILED, List.of(failures(accountKey), block(accountKey))));
    }

    @Override
    public void clearFailures(String accountKey) {
        RedisCommand.execute(() -> redis.delete(List.of(failures(accountKey), block(accountKey))));
    }

    private static String failures(String accountKey) {
        return "cb:login:fail:" + accountKey;
    }

    private static String block(String accountKey) {
        return "cb:login:block:" + accountKey;
    }
}
