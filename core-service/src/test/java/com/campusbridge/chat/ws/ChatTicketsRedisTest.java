package com.campusbridge.chat.ws;

import com.campusbridge.account.service.RefreshSessions;
import com.campusbridge.chat.service.ChatTicketService;
import com.campusbridge.common.error.ErrorCode;
import com.campusbridge.support.Requires;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import static com.campusbridge.support.BusinessAssertions.assertRejected;
import static com.campusbridge.support.ConcurrentActions.callTogether;
import static com.campusbridge.support.TestIds.uid;
import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("test")
@Requires.Redis
class ChatTicketsRedisTest {
    @Autowired private ChatTicketService tickets;
    @Autowired private RefreshSessions sessions;

    @Test
    void concurrentConsumptionSucceedsOnceAndRevokedSessionCannotIssueAnotherTicket() throws Exception {
        var session = sessions.open(uid(16));
        String ticket = tickets.issue(uid(16), session.sid());
        var results = callTogether(() -> tickets.consume(ticket), () -> tickets.consume(ticket));
        assertThat(results).filteredOn(java.util.Objects::nonNull).hasSize(1);
        sessions.logout(session.cookie());
        assertRejected(ErrorCode.AUTHENTICATION_REQUIRED, () -> tickets.issue(uid(16), session.sid()));
    }
}
