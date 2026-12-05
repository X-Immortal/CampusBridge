package com.campusbridge.core.account.event;

import com.campusbridge.core.account.service.LoginThrottle;
import com.campusbridge.core.account.service.RefreshSessions;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

public record AccountSessionsInvalidated(long userId, String preserveSid, boolean resetThrottle) {
    public AccountSessionsInvalidated(long userId, String preserveSid) {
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
                throttle.succeeded(Long.toString(event.userId()));
            }
        }
    }
}
