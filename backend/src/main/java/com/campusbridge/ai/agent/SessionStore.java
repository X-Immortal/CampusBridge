package com.campusbridge.ai.agent;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Comparator;
import java.util.Iterator;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** 会话仓库。M1 只在内存里；按 TTL 定期清理并限制最大会话数。 */
@Component
public class SessionStore {

    private static final Duration DEFAULT_TTL = Duration.ofHours(2);
    private static final int DEFAULT_MAX_SESSIONS = 2_000;

    private final Clock clock;
    private final Duration ttl;
    private final int maxSessions;
    private final Map<String, AgentSession> sessions = new ConcurrentHashMap<>();

    public SessionStore() {
        this(Clock.systemUTC(), DEFAULT_TTL, DEFAULT_MAX_SESSIONS);
    }

    @Autowired
    public SessionStore(Clock clock) {
        this(clock, DEFAULT_TTL, DEFAULT_MAX_SESSIONS);
    }

    public SessionStore(Clock clock, Duration ttl, int maxSessions) {
        this.clock = clock;
        this.ttl = ttl;
        this.maxSessions = Math.max(1, maxSessions);
    }

    public synchronized void save(AgentSession session) {
        purgeExpired();
        if (!sessions.containsKey(session.id())) {
            while (sessions.size() >= maxSessions) {
                evictOldest();
            }
        }
        sessions.put(session.id(), session);
    }

    public AgentSession get(String sessionId) {
        AgentSession session = sessions.get(sessionId);
        if (session == null) {
            throw new AssistantException(404, "SESSION_NOT_FOUND", "会话不存在或已过期：" + sessionId);
        }
        return session;
    }

    public boolean isOwnedBy(String sessionId, Long actorId) {
        if (sessionId == null || sessionId.isBlank() || actorId == null) {
            return false;
        }
        AgentSession session = sessions.get(sessionId);
        return session != null && actorId.equals(session.requesterId());
    }

    @Scheduled(fixedDelay = 60_000)
    public synchronized int purgeExpired() {
        Instant cutoff = clock.instant().minus(ttl);
        int removed = 0;
        Iterator<Map.Entry<String, AgentSession>> it = sessions.entrySet().iterator();
        while (it.hasNext()) {
            AgentSession session = it.next().getValue();
            if (session.updatedAt() == null || session.updatedAt().isBefore(cutoff)) {
                it.remove();
                removed++;
            }
        }
        return removed;
    }

    public int size() {
        return sessions.size();
    }

    private void evictOldest() {
        sessions.entrySet().stream()
                .min(Comparator.comparing(
                        entry -> entry.getValue().updatedAt(),
                        Comparator.nullsFirst(Comparator.naturalOrder())))
                .ifPresent(oldest -> sessions.remove(oldest.getKey()));
    }
}
