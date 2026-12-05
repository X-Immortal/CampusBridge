package com.campusbridge.core.account.session;

import com.campusbridge.core.common.LoginRateLimitException;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class LoginThrottle {
    private static final DefaultRedisScript<Long> SOURCE_WINDOW = new DefaultRedisScript<>("""
            local n = redis.call('INCR', KEYS[1])
            if n == 1 then redis.call('EXPIRE', KEYS[1], 60) end
            if n > 120 then return math.max(1, redis.call('TTL', KEYS[1])) end
            return 0
            """, Long.class);
    private static final DefaultRedisScript<Long> ACCOUNT_COOLDOWN = new DefaultRedisScript<>("""
            return math.ceil(math.max(0, redis.call('PTTL', KEYS[1])) / 1000)
            """, Long.class);
    private static final DefaultRedisScript<Long> FAILED = new DefaultRedisScript<>("""
            if redis.call('EXISTS', KEYS[2]) == 1 then return math.max(1, redis.call('TTL', KEYS[2])) end
            local n = redis.call('INCR', KEYS[1])
            if n == 1 then redis.call('EXPIRE', KEYS[1], 600) end
            if n >= 5 then
              redis.call('SET', KEYS[2], '1', 'EX', 60)
              redis.call('DEL', KEYS[1])
              return 60
            end
            return 0
            """, Long.class);
    private final StringRedisTemplate redis;

    public void checkIp(String ip) {
        String key = "cb:login:ip:" + AccountDigest.sha256(ip);
        enforce(AuthRedis.execute(() -> redis.execute(SOURCE_WINDOW, List.of(key))));
    }

    public void checkAccount(String accountKey) {
        enforce(AuthRedis.execute(() -> redis.execute(ACCOUNT_COOLDOWN, List.of(block(accountKey)))));
    }

    public void failed(String accountKey) {
        enforce(AuthRedis.execute(() -> redis.execute(FAILED, List.of(failures(accountKey), block(accountKey)))));
    }

    public void succeeded(String accountKey) {
        AuthRedis.execute(() -> redis.delete(List.of(failures(accountKey), block(accountKey))));
    }

    private static String failures(String accountKey) {
        return "cb:login:fail:" + accountKey;
    }

    private static String block(String accountKey) {
        return "cb:login:block:" + accountKey;
    }

    private static void enforce(Long seconds) {
        if (seconds != null && seconds > 0) {
            throw new LoginRateLimitException(seconds);
        }
    }
}
