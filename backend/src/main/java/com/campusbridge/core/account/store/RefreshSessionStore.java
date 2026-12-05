package com.campusbridge.core.account.store;

import com.campusbridge.core.account.session.RefreshSessionKey;
import java.time.Duration;
import java.time.Instant;
import java.util.List;

public interface RefreshSessionStore {
    enum Operation {
        VALIDATE, ROTATE, LOGOUT
    }

    boolean open(RefreshSessionKey session, Duration lifetime, RefreshSessionKey previous);
    long use(RefreshSessionKey session, Operation operation, String replacementDigest);
    List<String> revokeOthers(long userId, String preserveSid);
    boolean active(long userId, String sid);
    Instant expiresAt(long userId, String sid);
}
