package com.campusbridge.core.account.session;

import com.campusbridge.core.common.BusinessException;
import com.campusbridge.core.common.ErrorCode;
import com.campusbridge.core.common.event.SessionRevoked;
import java.security.SecureRandom;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class RefreshSessions implements SessionAccess {
    public static final Duration LIFETIME = Duration.ofDays(7);
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final DefaultRedisScript<Long> OPEN = new DefaultRedisScript<>("""
            local now = tonumber(redis.call('TIME')[1])
            redis.call('HSET', KEYS[1], 'current', ARGV[1])
            redis.call('EXPIRE', KEYS[1], ARGV[2])
            redis.call('ZREMRANGEBYSCORE', KEYS[2], '-inf', now)
            redis.call('ZADD', KEYS[2], now + ARGV[2], ARGV[3])
            redis.call('EXPIRE', KEYS[2], ARGV[2])
            if #KEYS == 4 then
              local current = redis.call('HGET', KEYS[3], 'current')
              if current and (current == ARGV[4] or redis.call('HEXISTS', KEYS[3], ARGV[4]) == 1) then
                redis.call('DEL', KEYS[3])
                redis.call('ZREM', KEYS[4], ARGV[5])
                return 1
              end
            end
            return 0
            """, Long.class);
    private static final DefaultRedisScript<Long> USE = new DefaultRedisScript<>("""
            local current = redis.call('HGET', KEYS[1], 'current')
            if not current then return 0 end
            if current ~= ARGV[1] and redis.call('HEXISTS', KEYS[1], ARGV[1]) == 0 then return 0 end
            if ARGV[3] == 'logout' or current ~= ARGV[1] then
              redis.call('DEL', KEYS[1])
              redis.call('ZREM', KEYS[2], ARGV[4])
              return -1
            end
            if ARGV[3] == 'rotate' then
              redis.call('HSET', KEYS[1], ARGV[1], 'used', 'current', ARGV[2])
            end
            return math.ceil(redis.call('PTTL', KEYS[1]) / 1000)
            """, Long.class);
    private static final DefaultRedisScript<List> REVOKE = new DefaultRedisScript<>("""
            local revoked = {}
            for _,sid in ipairs(redis.call('ZRANGE', KEYS[1], 0, -1)) do
              if sid ~= ARGV[1] then
                redis.call('ZREM', KEYS[1], sid)
                if redis.call('DEL', ARGV[2] .. sid) > 0 then table.insert(revoked, sid) end
              end
            end
            return revoked
            """, List.class);
    private final StringRedisTemplate redis;
    private final ApplicationEventPublisher events;

    public record Credential(long userId, String sid, String secret, long remainingSeconds) {
        public String cookie() {
            return userId + "." + sid + "." + secret;
        }
    }

    public Credential open(long userId) {
        return open(userId, null);
    }

    public Credential open(long userId, String previousCookie) {
        String sid = UUID.randomUUID().toString();
        String secret = secret();
        var previous = parse(previousCookie);
        List<String> keys = new ArrayList<>(keys(userId, sid));
        if (previous != null) {
            keys.addAll(keys(previous.userId(), previous.sid()));
        }
        Long revoked = AuthRedis.execute(() -> redis.execute(OPEN, keys, AccountDigest.sha256(secret),
                String.valueOf(LIFETIME.toSeconds()), sid,
                previous == null ? "" : previous.digest(), previous == null ? "" : previous.sid()));
        if (Long.valueOf(1).equals(revoked)) {
            events.publishEvent(new SessionRevoked(previous.userId(), previous.sid()));
        }
        return new Credential(userId, sid, secret, LIFETIME.toSeconds());
    }

    public long validate(String raw) {
        var cookie = requireCookie(raw);
        requireActive(use(cookie, "validate", ""));
        return cookie.userId();
    }

    public Credential rotate(String raw) {
        var cookie = requireCookie(raw);
        String replacement = secret();
        Long ttl = use(cookie, "rotate", AccountDigest.sha256(replacement));
        requireActive(ttl);
        return new Credential(cookie.userId(), cookie.sid(), replacement, ttl);
    }

    public void logout(String raw) {
        var cookie = parse(raw);
        if (cookie != null) {
            use(cookie, "logout", "");
        }
    }

    private Long use(ParsedCookie cookie, String mode, String replacementDigest) {
        Long ttl = AuthRedis.execute(() -> redis.execute(USE, keys(cookie.userId(), cookie.sid()), cookie.digest(),
                replacementDigest, mode, cookie.sid()));
        if (Long.valueOf(-1).equals(ttl)) {
            events.publishEvent(new SessionRevoked(cookie.userId(), cookie.sid()));
        }
        return ttl;
    }

    private void requireActive(Long ttl) {
        if (ttl == null || ttl <= 0) {
            throw new BusinessException(ErrorCode.AUTHENTICATION_REQUIRED);
        }
    }

    private ParsedCookie requireCookie(String raw) {
        var cookie = parse(raw);
        if (cookie == null) {
            throw new BusinessException(ErrorCode.AUTHENTICATION_REQUIRED);
        }
        return cookie;
    }

    private ParsedCookie parse(String raw) {
        String[] fields = raw == null ? new String[0] : raw.split("\\.", -1);
        if (fields.length != 3 || !fields[0].matches("[1-9][0-9]{0,17}") || !fields[1].matches("[0-9a-f-]{36}")
                || !fields[2].matches("[A-Za-z0-9_-]{43}")) {
            return null;
        }
        return new ParsedCookie(Long.parseLong(fields[0]), fields[1], AccountDigest.sha256(fields[2]));
    }

    private record ParsedCookie(long userId, String sid, String digest) {
    }

    public void revokeOthers(long userId, String preserveSid) {
        String prefix = prefix(userId);
        List<?> revoked = AuthRedis.execute(() -> redis.execute(REVOKE, List.of(prefix + "index"),
                preserveSid == null ? "" : preserveSid, prefix));
        if (revoked != null) {
            for (Object sid : revoked) {
                events.publishEvent(new SessionRevoked(userId, sid.toString()));
            }
        }
    }

    @Override
    public boolean active(long userId, String sid) {
        return sid != null && sid.matches("[0-9a-f-]{36}")
                && AuthRedis.execute(() -> redis.hasKey(prefix(userId) + sid));
    }

    private static List<String> keys(long userId, String sid) {
        return List.of(prefix(userId) + sid, prefix(userId) + "index");
    }

    private static String prefix(long userId) {
        return "cb:auth:{" + userId + "}:session:";
    }

    private static String secret() {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}
