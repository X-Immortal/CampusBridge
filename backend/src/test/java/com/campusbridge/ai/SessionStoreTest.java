package com.campusbridge.ai;

import com.campusbridge.ai.agent.AgentSession;
import com.campusbridge.ai.agent.AssistantException;
import com.campusbridge.ai.agent.SessionStore;
import com.campusbridge.ai.events.StreamEventLog;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** 覆盖会话仓库与事件流的 TTL 过期清理与容量上限淘汰。 */
class SessionStoreTest {

    @Test
    void sessionStorePurgesExpiredAndEvictsOldestWhenFull() {
        TokenServiceTest.MutableClock clock =
                new TokenServiceTest.MutableClock(Instant.parse("2026-11-30T00:00:00Z"));
        SessionStore store = new SessionStore(clock, Duration.ofMinutes(30), 2);

        store.save(new AgentSession("s-1", "tr-1", 1L, clock.instant()));
        clock.advanceSeconds(60);
        store.save(new AgentSession("s-2", "tr-2", 1L, clock.instant()));
        clock.advanceSeconds(60);
        store.save(new AgentSession("s-3", "tr-3", 1L, clock.instant()));

        assertThat(store.size()).isEqualTo(2);
        assertThatThrownBy(() -> store.get("s-1")).isInstanceOf(AssistantException.class);
        assertThat(store.get("s-2").id()).isEqualTo("s-2");
        assertThat(store.get("s-3").id()).isEqualTo("s-3");

        clock.advanceSeconds(31 * 60);
        int removed = store.purgeExpired();
        assertThat(removed).isEqualTo(2);
        assertThat(store.size()).isZero();
    }

    @Test
    void streamEventLogPurgesExpiredAndEvictsOldestStreamWhenFull() {
        TokenServiceTest.MutableClock clock =
                new TokenServiceTest.MutableClock(Instant.parse("2026-11-30T00:00:00Z"));
        StreamEventLog log = new StreamEventLog(clock, Duration.ofMinutes(30), 2);

        log.append("s-1", "text.delta", Map.of("text", "a"));
        clock.advanceSeconds(60);
        log.append("s-2", "text.delta", Map.of("text", "b"));
        clock.advanceSeconds(60);
        log.append("s-3", "text.delta", Map.of("text", "c"));

        assertThat(log.streamCount()).isEqualTo(2);
        assertThat(log.after("s-1", 0)).isEmpty();
        assertThat(log.after("s-2", 0)).hasSize(1);
        assertThat(log.after("s-3", 0)).hasSize(1);

        clock.advanceSeconds(31 * 60);
        int removed = log.purgeExpired();
        assertThat(removed).isEqualTo(2);
        assertThat(log.streamCount()).isZero();
    }
}
