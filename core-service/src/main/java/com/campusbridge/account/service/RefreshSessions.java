package com.campusbridge.account.service;

import com.campusbridge.account.session.RefreshSessionKey;
import java.time.Instant;
import java.util.UUID;

public interface RefreshSessions {
    record Credential(UUID userId, String sid, String secret, long remainingSeconds) {
        public String cookie() {
            return userId + "." + sid + "." + secret;
        }
    }

    default Credential open(UUID userId) {
        var credential = prepare(userId);
        open(credential, null);
        return credential;
    }

    Credential prepare(UUID userId);
    void open(Credential credential, String previousCookie);
    RefreshSessionKey validate(String raw);
    Credential rotate(RefreshSessionKey cookie);
    void logout(String raw);
    void revokeOthers(UUID userId, String preserveSid);
    boolean active(UUID userId, String sid);
    Instant requireActive(UUID userId, String sid);
}
