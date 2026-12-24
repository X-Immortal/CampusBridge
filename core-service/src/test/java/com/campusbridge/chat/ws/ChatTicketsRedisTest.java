package com.campusbridge.chat.ws;

import com.campusbridge.account.service.RefreshSessions;
import com.campusbridge.chat.service.ChatTicketService;
import com.campusbridge.common.error.ErrorCode;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import static com.campusbridge.support.BusinessAssertions.assertRejected;
import static com.campusbridge.support.ConcurrentActions.callTogether;
import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("test")
@EnabledIfEnvironmentVariable(named = "CAMPUSBRIDGE_TEST_REDIS_PORT", matches = ".+")
class ChatTicketsRedisTest {
    @Autowired private ChatTicketService tickets;
    @Autowired private RefreshSessions sessions;

    @Test
    void concurrentConsumptionSucceedsOnceAndRevokedSessionCannotIssueAnotherTicket() throws Exception {
        var session = sessions.open(16L);
        String ticket = tickets.issue(16L, session.sid());
        var results = callTogether(() -> tickets.consume(ticket), () -> tickets.consume(ticket));
        assertThat(results).filteredOn(java.util.Objects::nonNull).hasSize(1);
        sessions.logout(session.cookie());
        assertRejected(ErrorCode.AUTHENTICATION_REQUIRED, () -> tickets.issue(16L, session.sid()));
    }
}
