package com.campusbridge.account.event;

import com.campusbridge.account.service.LoginThrottle;
import com.campusbridge.account.service.RefreshSessions;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

public record AccountSessionsInvalidated(UUID userId, String preserveSid, boolean resetThrottle) {
    public AccountSessionsInvalidated(UUID userId, String preserveSid) {
        this(userId, preserveSid, false);
    }

    @Component
    @RequiredArgsConstructor
    static class Listener {
        private final RefreshSessions sessions;
        private final LoginThrottle throttle;

        @TransactionalEventListener
        public void afterCommit(AccountSessionsInvalidated event) {
            sessions.revokeOthers(event.userId(), event.preserveSid());
            if (event.resetThrottle()) {
                throttle.succeeded(event.userId().toString());
            }
        }
    }
}
