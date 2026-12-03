package com.campusbridge.ai.events;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 每个会话一条流：序号从 1 开始单调 +1，供 {@code GET /api/stream?sessionId=&after=} 重放。
 *
 * <p>内存环按会话保留最近事件，定时清理过期会话并限制最大流数量。</p>
 */
@Component
public class StreamEventLog {

    public static final String PROTOCOL = "campushub.stream.v1";

    private static final Duration DEFAULT_TTL = Duration.ofHours(2);
    private static final int DEFAULT_MAX_STREAMS = 2_000;

    private final Clock clock;
    private final Duration ttl;
    private final int maxStreams;
    private final Map<String, SessionStream> streams = new ConcurrentHashMap<>();

    public StreamEventLog() {
        this(Clock.systemUTC(), DEFAULT_TTL, DEFAULT_MAX_STREAMS);
    }

    @Autowired
    public StreamEventLog(Clock clock) {
        this(clock, DEFAULT_TTL, DEFAULT_MAX_STREAMS);
    }

    public StreamEventLog(Clock clock, Duration ttl, int maxStreams) {
        this.clock = clock;
        this.ttl = ttl;
        this.maxStreams = Math.max(1, maxStreams);
    }

    /** 追加一条事件并返回它；sequence 由本会话自己维护。 */
    public StreamEvent append(String sessionId, String kind, Map<String, Object> payload) {
        SessionStream stream = streams.get(sessionId);
        if (stream == null) {
            synchronized (this) {
                stream = streams.get(sessionId);
                if (stream == null) {
                    purgeExpired();
                    while (streams.size() >= maxStreams) {
                        evictOldest();
                    }
                    stream = new SessionStream(clock.instant());
                    streams.put(sessionId, stream);
                }
            }
        }
        return stream.append(sessionId, kind, payload, clock.instant());
    }

    /** 取 sequence > after 的事件（按序号升序）。 */
    public List<StreamEvent> after(String sessionId, long after) {
        SessionStream stream = streams.get(sessionId);
        if (stream == null) {
            return List.of();
        }
        return stream.after(after);
    }

    /** 该会话最后一条事件的序号；没有事件时为 0。 */
    public long lastSequence(String sessionId) {
        SessionStream stream = streams.get(sessionId);
        return stream == null ? 0L : stream.lastSequence();
    }

    /** 该会话是否已经发过 stream.end（避免重复确认时追加第二条结束帧）。 */
    public boolean hasEnded(String sessionId) {
        SessionStream stream = streams.get(sessionId);
        return stream != null && "stream.end".equals(stream.lastKind());
    }

    public void clear(String sessionId) {
        streams.remove(sessionId);
    }

    @Scheduled(fixedDelay = 60_000)
    public synchronized int purgeExpired() {
        Instant cutoff = clock.instant().minus(ttl);
        int removed = 0;
        Iterator<Map.Entry<String, SessionStream>> it = streams.entrySet().iterator();
        while (it.hasNext()) {
            if (it.next().getValue().lastUpdatedAt().isBefore(cutoff)) {
                it.remove();
                removed++;
            }
        }
        return removed;
    }

    public int streamCount() {
        return streams.size();
    }

    private void evictOldest() {
        streams.entrySet().stream()
                .min(Comparator.comparing(entry -> entry.getValue().lastUpdatedAt()))
                .ifPresent(oldest -> streams.remove(oldest.getKey()));
    }

    private static final class SessionStream {
        private final List<StreamEvent> events = new ArrayList<>();
        private long sequence = 0L;
        private volatile Instant lastUpdatedAt;

        SessionStream(Instant now) {
            this.lastUpdatedAt = now;
        }

        synchronized StreamEvent append(String sessionId, String kind, Map<String, Object> payload, Instant now) {
            sequence += 1;
            lastUpdatedAt = now;
            StreamEvent event = new StreamEvent(
                    PROTOCOL,
                    "evt-" + sessionId + "-" + sequence,
                    sequence,
                    sessionId,
                    now.toString(),
                    kind,
                    payload == null ? Map.of() : payload);
            events.add(event);
            return event;
        }

        Instant lastUpdatedAt() {
            return lastUpdatedAt;
        }

        synchronized List<StreamEvent> after(long after) {
            List<StreamEvent> result = new ArrayList<>();
            for (StreamEvent event : events) {
                if (event.sequence() > after) {
                    result.add(event);
                }
            }
            return result;
        }

        synchronized long lastSequence() {
            return sequence;
        }

        synchronized String lastKind() {
            return events.isEmpty() ? "" : events.get(events.size() - 1).kind();
        }
    }
}
