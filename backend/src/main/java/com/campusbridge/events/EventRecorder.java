package com.campusbridge.events;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentLinkedDeque;
import java.util.concurrent.atomic.AtomicLong;

/**
 * 事件记录器：内存环 + 数据库落盘双写。
 *
 * <p>数据库写失败不会阻断业务路径，但会累计失败次数并记录日志，便于观测和排查落盘异常。</p>
 */
@Component
public class EventRecorder {

    private static final Logger LOG = LoggerFactory.getLogger(EventRecorder.class);
    private static final int MAX_RECENT = 500;

    private final JdbcTemplate jdbcTemplate;
    private final ObjectMapper objectMapper;
    private final VersionInfo versionInfo;
    private final ConcurrentLinkedDeque<AiEvent> recent = new ConcurrentLinkedDeque<>();
    private final AtomicLong sequence = new AtomicLong();
    private final AtomicLong persistFailureCount = new AtomicLong();

    public EventRecorder(JdbcTemplate jdbcTemplate, ObjectMapper objectMapper, VersionInfo versionInfo) {
        this.jdbcTemplate = jdbcTemplate;
        this.objectMapper = objectMapper;
        this.versionInfo = versionInfo;
    }

    public AiEvent record(String type, String traceId, String sessionId, Map<String, Object> payload) {
        Map<String, Object> enriched = new LinkedHashMap<>();
        if (payload != null) {
            enriched.putAll(payload);
        }
        if (versionInfo != null) {
            versionInfo.current().forEach(enriched::putIfAbsent);
        }
        AiEvent event = new AiEvent(
                sequence.incrementAndGet(),
                type,
                traceId,
                sessionId,
                enriched,
                Instant.now());
        recent.addFirst(event);
        while (recent.size() > MAX_RECENT) {
            recent.removeLast();
        }
        persist(event);
        return event;
    }

    public List<AiEvent> recent(int limit) {
        List<AiEvent> result = new ArrayList<>();
        for (AiEvent event : recent) {
            if (result.size() >= limit) {
                break;
            }
            result.add(event);
        }
        return result;
    }

    public List<AiEvent> bySession(String sessionId) {
        List<AiEvent> result = new ArrayList<>();
        for (AiEvent event : recent) {
            if (sessionId == null || sessionId.equals(event.sessionId())) {
                result.add(event);
            }
        }
        return result;
    }

    /** 一个 trace_id 串起客户端请求 → Agent → 模型 → 工具。 */
    public List<AiEvent> byTrace(String traceId) {
        List<AiEvent> result = new ArrayList<>();
        for (AiEvent event : recent) {
            if (traceId == null || traceId.equals(event.traceId())) {
                result.add(event);
            }
        }
        return result;
    }

    public long persistFailureCount() {
        return persistFailureCount.get();
    }

    private void persist(AiEvent event) {
        try {
            jdbcTemplate.update(
                    "INSERT INTO ai_event (seq, event_type, trace_id, session_id, payload, created_at) "
                            + "VALUES (?, ?, ?, ?, ?, ?)",
                    event.seq(),
                    event.type(),
                    event.traceId(),
                    event.sessionId(),
                    toJson(event.payload()),
                    java.sql.Timestamp.from(event.createdAt()));
        } catch (RuntimeException ex) {
            long failures = persistFailureCount.incrementAndGet();
            LOG.warn("事件落盘失败（累计 {} 次，type={}，traceId={}）：{}",
                    failures, event.type(), event.traceId(), ex.getMessage());
        }
    }

    private String toJson(Map<String, Object> payload) {
        try {
            return objectMapper.writeValueAsString(payload);
        } catch (Exception e) {
            return "{}";
        }
    }
}
