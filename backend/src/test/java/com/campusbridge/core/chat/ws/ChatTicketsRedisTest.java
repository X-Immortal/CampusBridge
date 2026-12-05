package com.campusbridge.core.chat.ws;

import com.campusbridge.core.account.session.RefreshSessions;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("test")
@EnabledIfEnvironmentVariable(named = "CAMPUSBRIDGE_TEST_REDIS_PORT", matches = ".+")
class ChatTicketsRedisTest {
    @Autowired private ChatTickets tickets;
    @Autowired private RefreshSessions sessions;

    @Test
    void concurrentConsumptionSucceedsOnceAndRevokedSessionCannotUpgrade() throws Exception {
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
        String outstanding = tickets.issue(16L, session.sid());
        sessions.logout(session.cookie());
        assertThat(tickets.consume(outstanding)).isNull();
    }
}
