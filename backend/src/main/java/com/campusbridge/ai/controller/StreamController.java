package com.campusbridge.ai.controller;

import com.campusbridge.ai.agent.AgentIdentityPort;
import com.campusbridge.ai.agent.AgentSession;
import com.campusbridge.ai.agent.AssistantException;
import com.campusbridge.ai.agent.SessionStore;
import com.campusbridge.ai.events.StreamEvent;
import com.campusbridge.ai.events.StreamEventLog;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.annotation.PreDestroy;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.List;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.SynchronousQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 只推送通道：{@code GET /api/stream?sessionId=&after=}。
 *
 * <p>实现按 contract/PROTOCOL.md §1/§4/§5：
 * 只发 {@link StreamEvent} 信封；断开重连用 after 补放；
 * 发了 {@code stream.end} 就收尾，不产生任何业务事实。</p>
 *
 * <p>M2 演示版：事件来自 {@link StreamEventLog} 的内存环，轮询 150ms 推送。</p>
 */
@RestController
public class StreamController {

    private static final long CONNECTION_TIMEOUT_MS = 120_000L;
    private static final long INITIAL_DELAY_MS = 25L;
    private static final long POLL_INTERVAL_MS = 150L;
    private static final long IDLE_HEARTBEAT_MS = 15_000L;
    private static final int DEFAULT_MAX_POOL_SIZE = 64;
    private static final long KEEP_ALIVE_SECONDS = 60L;

    private final StreamEventLog events;
    private final SessionStore sessions;
    private final AgentIdentityPort currentUser;
    private final ObjectMapper objectMapper;
    private final ThreadPoolExecutor pumpExecutor;

    @Autowired
    public StreamController(
            StreamEventLog events,
            SessionStore sessions,
            AgentIdentityPort currentUser,
            ObjectMapper objectMapper) {
        this(events, sessions, currentUser, objectMapper, DEFAULT_MAX_POOL_SIZE);
    }

    public StreamController(
            StreamEventLog events,
            SessionStore sessions,
            AgentIdentityPort currentUser,
            ObjectMapper objectMapper,
            int maxConcurrentStreams) {
        this.events = events;
        this.sessions = sessions;
        this.currentUser = currentUser;
        this.objectMapper = objectMapper;
        int maxPool = Math.max(1, maxConcurrentStreams);
        AtomicInteger threadSeq = new AtomicInteger();
        this.pumpExecutor = new ThreadPoolExecutor(
                0,
                maxPool,
                KEEP_ALIVE_SECONDS,
                TimeUnit.SECONDS,
                new SynchronousQueue<>(),
                runnable -> {
                    Thread thread = new Thread(runnable, "campusbridge-sse-" + threadSeq.incrementAndGet());
                    thread.setDaemon(true);
                    return thread;
                });
    }

    @PreDestroy
    public void shutdown() {
        pumpExecutor.shutdownNow();
    }

    public int activeStreamCount() {
        return pumpExecutor.getActiveCount();
    }

    @GetMapping(value = "/api/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter stream(
            HttpServletRequest request,
            @RequestParam String sessionId,
            @RequestParam(defaultValue = "0") long after) {
        Long actorId = currentUser.requireActor(request).userId();
        AgentSession session = sessions.get(sessionId);
        if (!actorId.equals(session.requesterId())) {
            throw new AssistantException(403, "SESSION_FORBIDDEN", "无权操作他人会话");
        }
        SseEmitter emitter = createEmitter(CONNECTION_TIMEOUT_MS);
        AtomicBoolean closed = new AtomicBoolean(false);
        emitter.onCompletion(() -> closed.set(true));
        emitter.onTimeout(() -> {
            closed.set(true);
            emitter.complete();
        });
        emitter.onError(ex -> closed.set(true));
        try {
            pumpExecutor.execute(() -> pump(sessionId, after, emitter, closed));
        } catch (RejectedExecutionException full) {
            closed.set(true);
            throw new AssistantException(503, "STREAM_BUSY", "当前流式连接已满，请稍后重试");
        }
        return emitter;
    }

    protected SseEmitter createEmitter(long timeoutMs) {
        return new SseEmitter(timeoutMs);
    }

    private void pump(String sessionId, long after, SseEmitter emitter, AtomicBoolean closed) {
        long cursor = Math.max(after, 0L);
        long startedAt = System.currentTimeMillis();
        long lastWriteAt = startedAt;

        try {
            // 让出极短窗口以便 Servlet 过滤器链完成响应头写入，再开始异步推送
            Thread.sleep(INITIAL_DELAY_MS);
            while (!closed.get() && System.currentTimeMillis() - startedAt < CONNECTION_TIMEOUT_MS) {
                List<StreamEvent> batch = events.after(sessionId, cursor);
                if (!batch.isEmpty()) {
                    for (StreamEvent event : batch) {
                        if (closed.get()) {
                            return;
                        }
                        String json = objectMapper.writeValueAsString(event);
                        emitter.send(SseEmitter.event()
                                .id(String.valueOf(event.sequence()))
                                .name("message")
                                .data(json, MediaType.TEXT_PLAIN));
                        cursor = event.sequence();
                        lastWriteAt = System.currentTimeMillis();
                        if ("stream.end".equals(event.kind())) {
                            closed.set(true);
                            emitter.complete();
                            return;
                        }
                    }
                } else if (System.currentTimeMillis() - lastWriteAt >= IDLE_HEARTBEAT_MS) {
                    emitter.send(SseEmitter.event().comment("ping"));
                    lastWriteAt = System.currentTimeMillis();
                }
                Thread.sleep(POLL_INTERVAL_MS);
            }
            if (closed.compareAndSet(false, true)) {
                emitter.complete();
            }
        } catch (InterruptedException interrupted) {
            closed.set(true);
            Thread.currentThread().interrupt();
            emitter.complete();
        } catch (Exception error) {
            if (closed.compareAndSet(false, true)) {
                emitter.completeWithError(error);
            }
        }
    }
}
