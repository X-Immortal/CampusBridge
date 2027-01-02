package com.campusbridge.account.store;

import com.campusbridge.account.session.RefreshSessionKey;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public interface RefreshSessionStore {
    enum Operation {
        VALIDATE, ROTATE, LOGOUT
    }

    boolean open(RefreshSessionKey session, Duration lifetime, RefreshSessionKey previous);
    long use(RefreshSessionKey session, Operation operation, String replacementDigest);
    List<String> revokeOthers(UUID userId, String preserveSid);
    boolean active(UUID userId, String sid);
    Instant expiresAt(UUID userId, String sid);
}
