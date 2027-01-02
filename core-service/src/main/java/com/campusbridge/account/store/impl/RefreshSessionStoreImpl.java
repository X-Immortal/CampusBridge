package com.campusbridge.account.store.impl;

import com.campusbridge.account.session.RefreshSessionKey;
import com.campusbridge.account.store.RefreshSessionStore;
import com.campusbridge.common.store.RedisCommand;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class RefreshSessionStoreImpl implements RefreshSessionStore {
    private static final RedisScript<Long> OPEN = RedisScript.of(
            new ClassPathResource("redis/refresh-open.lua"), Long.class);
    private static final RedisScript<Long> USE = RedisScript.of(
            new ClassPathResource("redis/refresh-use.lua"), Long.class);
    private static final RedisScript<List> REVOKE = RedisScript.of(
            new ClassPathResource("redis/refresh-revoke.lua"), List.class);

    private final StringRedisTemplate redis;

    @Override
    public boolean open(RefreshSessionKey session, Duration lifetime, RefreshSessionKey previous) {
        List<String> keys = new ArrayList<>(keys(session));
        if (previous != null) {
            keys.addAll(keys(previous));
        }
        Long revoked = RedisCommand.execute(() -> redis.execute(OPEN, keys, session.digest(),
                String.valueOf(lifetime.toSeconds()), session.sid(),
                previous == null ? "" : previous.digest(), previous == null ? "" : previous.sid()));
        return Long.valueOf(1).equals(revoked);
    }

    @Override
    public long use(RefreshSessionKey session, Operation operation, String replacementDigest) {
        Long ttl = RedisCommand.execute(() -> redis.execute(USE, keys(session), session.digest(),
                replacementDigest, operation.name().toLowerCase(Locale.ROOT), session.sid()));
        return ttl == null ? 0 : ttl;
    }

    @Override
    public List<String> revokeOthers(UUID userId, String preserveSid) {
        String prefix = prefix(userId);
        List<?> revoked = RedisCommand.execute(() -> redis.execute(REVOKE, List.of(prefix + "index"),
                preserveSid == null ? "" : preserveSid, prefix));
        return revoked == null ? List.of() : revoked.stream().map(Object::toString).toList();
    }

    @Override
    public boolean active(UUID userId, String sid) {
        return Boolean.TRUE.equals(RedisCommand.execute(() -> redis.hasKey(prefix(userId) + sid)));
    }

    @Override
    public Instant expiresAt(UUID userId, String sid) {
        Instant now = Instant.now();
        Long millis = RedisCommand.execute(() -> redis.getExpire(prefix(userId) + sid, TimeUnit.MILLISECONDS));
        return millis == null || millis <= 0 ? null : now.plusMillis(millis);
    }

    private static List<String> keys(RefreshSessionKey key) {
        return List.of(prefix(key.userId()) + key.sid(), prefix(key.userId()) + "index");
    }

    private static String prefix(UUID userId) {
        return "cb:auth:{" + userId + "}:session:";
    }
}
