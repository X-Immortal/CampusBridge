package com.campusbridge.core.account.store;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

public interface RefreshSessionStore {
    record Key(long userId, String sid, String digest) {
    }

    enum Operation {
        VALIDATE, ROTATE, LOGOUT
    }

    boolean open(Key session, Duration lifetime, Key previous);
    long use(Key session, Operation operation, String replacementDigest);
    List<String> revokeOthers(long userId, String preserveSid);
    boolean active(long userId, String sid);
    Instant expiresAt(long userId, String sid);
}
