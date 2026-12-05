package com.campusbridge.core.account.store.impl;

import com.campusbridge.core.account.session.RefreshSessionKey;
import com.campusbridge.core.account.store.RefreshSessionStore;
import com.campusbridge.core.common.store.AuthRedis;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.TimeUnit;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class RefreshSessionStoreImpl implements RefreshSessionStore {
    private static final DefaultRedisScript<Long> OPEN = AuthRedis.script("refresh-open", Long.class);
    private static final DefaultRedisScript<Long> USE = AuthRedis.script("refresh-use", Long.class);
    private static final DefaultRedisScript<List> REVOKE = AuthRedis.script("refresh-revoke", List.class);

    private final StringRedisTemplate redis;

    @Override
    public boolean open(RefreshSessionKey session, Duration lifetime, RefreshSessionKey previous) {
        List<String> keys = new ArrayList<>(keys(session));
        if (previous != null) {
            keys.addAll(keys(previous));
        }
        Long revoked = AuthRedis.execute(() -> redis.execute(OPEN, keys, session.digest(),
                String.valueOf(lifetime.toSeconds()), session.sid(),
                previous == null ? "" : previous.digest(), previous == null ? "" : previous.sid()));
        return Long.valueOf(1).equals(revoked);
    }

    @Override
    public long use(RefreshSessionKey session, Operation operation, String replacementDigest) {
        Long ttl = AuthRedis.execute(() -> redis.execute(USE, keys(session), session.digest(),
                replacementDigest, operation.name().toLowerCase(Locale.ROOT), session.sid()));
        return ttl == null ? 0 : ttl;
    }

    @Override
    public List<String> revokeOthers(long userId, String preserveSid) {
        String prefix = prefix(userId);
        List<?> revoked = AuthRedis.execute(() -> redis.execute(REVOKE, List.of(prefix + "index"),
                preserveSid == null ? "" : preserveSid, prefix));
        return revoked == null ? List.of() : revoked.stream().map(Object::toString).toList();
    }

    @Override
    public boolean active(long userId, String sid) {
        return Boolean.TRUE.equals(AuthRedis.execute(() -> redis.hasKey(prefix(userId) + sid)));
    }

    @Override
    public Instant expiresAt(long userId, String sid) {
        Instant now = Instant.now();
        Long millis = AuthRedis.execute(() -> redis.getExpire(prefix(userId) + sid, TimeUnit.MILLISECONDS));
        return millis == null || millis <= 0 ? null : now.plusMillis(millis);
    }

    private static List<String> keys(RefreshSessionKey key) {
        return List.of(prefix(key.userId()) + key.sid(), prefix(key.userId()) + "index");
    }

    private static String prefix(long userId) {
        return "cb:auth:{" + userId + "}:session:";
    }
}
