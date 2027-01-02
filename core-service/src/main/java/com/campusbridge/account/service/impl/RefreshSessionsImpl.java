package com.campusbridge.account.service.impl;

import com.campusbridge.account.service.RefreshSessions;
import com.campusbridge.account.session.AccountDigest;
import com.campusbridge.account.session.RefreshSessionKey;
import com.campusbridge.account.store.RefreshSessionStore.Operation;
import com.campusbridge.account.store.RefreshSessionStore;
import com.campusbridge.common.error.BusinessException;
import com.campusbridge.common.error.ErrorCode;
import com.campusbridge.common.event.SessionRevoked;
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
public class RefreshSessionsImpl implements RefreshSessions {
    private static final Duration LIFETIME = Duration.ofDays(7);
    private static final SecureRandom RANDOM = new SecureRandom();
    private final RefreshSessionStore store;
    private final ApplicationEventPublisher events;

    @Override
    public Credential prepare(UUID userId) {
        return new Credential(userId, UUID.randomUUID().toString(), secret(), LIFETIME.toSeconds());
    }

    @Override
    public void open(Credential credential, String previousCookie) {
        var previous = parse(previousCookie);
        var key = new RefreshSessionKey(credential.userId(), credential.sid(),
                AccountDigest.sha256(credential.secret()));
        if (store.open(key, LIFETIME, previous)) {
            events.publishEvent(new SessionRevoked(previous.userId(), previous.sid()));
        }
    }

    @Override
    public RefreshSessionKey validate(String raw) {
        var cookie = requireCookie(raw);
        requireActive(use(cookie, Operation.VALIDATE, ""));
        return cookie;
    }

    @Override
    public Credential rotate(RefreshSessionKey cookie) {
        String replacement = secret();
        long ttl = use(cookie, Operation.ROTATE, AccountDigest.sha256(replacement));
        requireActive(ttl);
        return new Credential(cookie.userId(), cookie.sid(), replacement, ttl);
    }

    @Override
    public void logout(String raw) {
        var cookie = parse(raw);
        if (cookie != null) {
            use(cookie, Operation.LOGOUT, "");
        }
    }

    private long use(RefreshSessionKey cookie, Operation operation, String replacementDigest) {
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

    private RefreshSessionKey requireCookie(String raw) {
        var cookie = parse(raw);
        if (cookie == null) {
            throw new BusinessException(ErrorCode.AUTHENTICATION_REQUIRED);
        }
        return cookie;
    }

    private RefreshSessionKey parse(String raw) {
        String[] fields = raw == null ? new String[0] : raw.split("\\.", -1);
        if (fields.length != 3 || !fields[0].matches("[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}")
                || !validSid(fields[1])
                || !fields[2].matches("[A-Za-z0-9_-]{43}")) {
            return null;
        }
        return new RefreshSessionKey(UUID.fromString(fields[0]), fields[1], AccountDigest.sha256(fields[2]));
    }

    @Override
    public void revokeOthers(UUID userId, String preserveSid) {
        store.revokeOthers(userId, preserveSid).forEach(sid -> events.publishEvent(new SessionRevoked(userId, sid)));
    }

    @Override
    public boolean active(UUID userId, String sid) {
        return validSid(sid) && store.active(userId, sid);
    }

    @Override
    public Instant requireActive(UUID userId, String sid) {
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
