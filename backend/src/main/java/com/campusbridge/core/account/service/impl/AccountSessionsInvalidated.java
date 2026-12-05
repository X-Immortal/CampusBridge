package com.campusbridge.core.account.service.impl;

import com.campusbridge.core.account.session.RefreshSessions;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

public record AccountSessionsInvalidated(long userId, String preserveSid) {
    @Component
    @RequiredArgsConstructor
    static class Listener {
        private final RefreshSessions sessions;

        @TransactionalEventListener
        public void afterCommit(AccountSessionsInvalidated event) {
            sessions.revokeOthers(event.userId(), event.preserveSid());
        }
    }
}
