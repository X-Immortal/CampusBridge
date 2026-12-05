package com.campusbridge.core.account.service;

import com.campusbridge.core.account.session.RefreshSessionKey;
import java.time.Instant;

public interface RefreshSessions {
    record Credential(long userId, String sid, String secret, long remainingSeconds) {
        public String cookie() {
            return userId + "." + sid + "." + secret;
        }
    }

    default Credential open(long userId) {
        return open(userId, null);
    }

    Credential open(long userId, String previousCookie);
    RefreshSessionKey validate(String raw);
    Credential rotate(RefreshSessionKey cookie);
    void logout(String raw);
    void revokeOthers(long userId, String preserveSid);
    boolean active(long userId, String sid);
    Instant requireActive(long userId, String sid);
}
