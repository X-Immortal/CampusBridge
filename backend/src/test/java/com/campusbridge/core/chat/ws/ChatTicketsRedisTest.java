package com.campusbridge.core.chat.ws;

import com.campusbridge.core.account.session.SessionAccess;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@SpringBootTest
@ActiveProfiles("test")
@EnabledIfEnvironmentVariable(named = "CAMPUSBRIDGE_TEST_REDIS_PORT", matches = ".+")
class ChatTicketsRedisTest {
    @Autowired private ChatTickets tickets;
    @MockitoBean private SessionAccess sessions;

    @Test
    void concurrentConsumptionSucceedsOnceAndRevokedSessionCannotUpgrade() throws Exception {
        when(sessions.active(16L, "active")).thenReturn(true);
        String ticket = tickets.issue(16L, "active");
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
        assertThat(tickets.consume(tickets.issue(16L, "revoked"))).isNull();
    }
}
