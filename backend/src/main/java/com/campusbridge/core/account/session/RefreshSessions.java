package com.campusbridge.core.account.session;

import com.campusbridge.core.account.store.RefreshSessionStore;
import com.campusbridge.core.account.store.RefreshSessionStore.Key;
import com.campusbridge.core.account.store.RefreshSessionStore.Operation;
import com.campusbridge.core.common.BusinessException;
import com.campusbridge.core.common.ErrorCode;
import com.campusbridge.core.common.event.SessionRevoked;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class RefreshSessions {
    public static final Duration LIFETIME = Duration.ofDays(7);
    private static final SecureRandom RANDOM = new SecureRandom();
    private final RefreshSessionStore store;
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
        if (store.open(new Key(userId, sid, AccountDigest.sha256(secret)), LIFETIME, previous)) {
            events.publishEvent(new SessionRevoked(previous.userId(), previous.sid()));
        }
        return new Credential(userId, sid, secret, LIFETIME.toSeconds());
    }

    public long validate(String raw) {
        var cookie = requireCookie(raw);
        requireActive(use(cookie, Operation.VALIDATE, ""));
        return cookie.userId();
    }

    public Credential rotate(String raw) {
        var cookie = requireCookie(raw);
        String replacement = secret();
        long ttl = use(cookie, Operation.ROTATE, AccountDigest.sha256(replacement));
        requireActive(ttl);
        return new Credential(cookie.userId(), cookie.sid(), replacement, ttl);
    }

    public void logout(String raw) {
        var cookie = parse(raw);
        if (cookie != null) {
            use(cookie, Operation.LOGOUT, "");
        }
    }

    private long use(Key cookie, Operation operation, String replacementDigest) {
        long ttl = store.use(cookie, operation, replacementDigest);
        if (ttl == -1) {
            events.publishEvent(new SessionRevoked(cookie.userId(), cookie.sid()));
        }
        return ttl;
    }

    private void requireActive(long ttl) {
        if (ttl <= 0) {
            throw new BusinessException(ErrorCode.AUTHENTICATION_REQUIRED);
        }
    }

    private Key requireCookie(String raw) {
        var cookie = parse(raw);
        if (cookie == null) {
            throw new BusinessException(ErrorCode.AUTHENTICATION_REQUIRED);
        }
        return cookie;
    }

    private Key parse(String raw) {
        String[] fields = raw == null ? new String[0] : raw.split("\\.", -1);
        if (fields.length != 3 || !fields[0].matches("[1-9][0-9]{0,17}") || !fields[1].matches("[0-9a-f-]{36}")
                || !fields[2].matches("[A-Za-z0-9_-]{43}")) {
            return null;
        }
        return new Key(Long.parseLong(fields[0]), fields[1], AccountDigest.sha256(fields[2]));
    }

    public void revokeOthers(long userId, String preserveSid) {
        store.revokeOthers(userId, preserveSid).forEach(sid -> events.publishEvent(new SessionRevoked(userId, sid)));
    }

    public boolean active(long userId, String sid) {
        return validSid(sid) && store.active(userId, sid);
    }

    public Instant requireActive(long userId, String sid) {
        Instant expiresAt = validSid(sid) ? store.expiresAt(userId, sid) : null;
        if (expiresAt == null || !expiresAt.isAfter(Instant.now())) {
            throw new BusinessException(ErrorCode.AUTHENTICATION_REQUIRED);
        }
        return expiresAt;
    }

    private static boolean validSid(String sid) {
        return sid != null && sid.matches("[0-9a-f-]{36}");
    }

    private static String secret() {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}
