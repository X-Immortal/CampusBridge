package com.campusbridge.core.chat.ws;

import com.campusbridge.core.account.service.RefreshSessions;
import com.campusbridge.core.chat.service.ChatTicketService;
import com.campusbridge.core.common.BusinessException;
import com.campusbridge.core.common.ErrorCode;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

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
        var pool = Executors.newFixedThreadPool(2);
        try {
            var first = pool.submit(() -> tickets.consume(ticket));
            var second = pool.submit(() -> tickets.consume(ticket));
            int consumed = (first.get(5, TimeUnit.SECONDS) != null ? 1 : 0)
                    + (second.get(5, TimeUnit.SECONDS) != null ? 1 : 0);
            assertThat(consumed).isOne();
        } finally {
            pool.shutdownNow();
        }
        sessions.logout(session.cookie());
        assertThatExceptionOfType(BusinessException.class).isThrownBy(() -> tickets.issue(16L, session.sid()))
                .extracting(BusinessException::getErrorCode).isEqualTo(ErrorCode.AUTHENTICATION_REQUIRED);
    }
}
