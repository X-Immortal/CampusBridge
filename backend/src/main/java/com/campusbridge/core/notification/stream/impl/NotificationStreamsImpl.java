package com.campusbridge.core.notification.stream.impl;

import com.campusbridge.core.notification.enums.NotificationStreamEvent;
import com.campusbridge.core.account.service.AuthService;
import com.campusbridge.core.common.BusinessException;
import com.campusbridge.core.common.ErrorCode;
import com.campusbridge.core.common.event.SessionRevoked;
import com.campusbridge.core.notification.event.NotificationChanged;
import com.campusbridge.core.notification.stream.NotificationStreams;
import java.io.IOException;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.Executor;
import java.util.concurrent.RejectedExecutionException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.event.ContextClosedEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@Component
@Slf4j
public class NotificationStreamsImpl implements NotificationStreams {
    private static final int MAX_PENDING = 64;
    private final Map<Long, Set<Connection>> connections = new HashMap<>();
    private final AuthService auth;
    private final Executor sender;
    private boolean stopping;

    public NotificationStreamsImpl(AuthService auth, @Qualifier("notificationSends") Executor sender) {
        this.auth = auth;
        this.sender = sender;
    }

    @Override
    public SseEmitter subscribe(long userId, String sid) {
        Connection connection = new Connection(userId, sid);
        synchronized (connections) {
            if (sid == null || stopping) {
                throw new BusinessException(ErrorCode.AUTHENTICATION_REQUIRED);
            }
            connections.computeIfAbsent(userId, ignored -> new HashSet<>()).add(connection);
        }
        try {
            // 登记后复查，可捕获过滤器认证与建立长连接之间发生的会话撤销。
            Instant expiresAt = auth.requireActiveSession(sid, userId);
            long timeout = Duration.between(Instant.now(), expiresAt).toMillis();
            if (timeout <= 0 || !connection.activate(timeout)) {
                throw new BusinessException(ErrorCode.AUTHENTICATION_REQUIRED);
            }
            connection.schedule();
            return connection.emitter;
        } catch (RuntimeException ex) {
            connection.close();
            throw ex;
        }
    }

    @TransactionalEventListener
    public void changed(NotificationChanged event) {
        for (Connection connection : forUser(event.receiverId())) {
            connection.offer(SseEmitter.event().name(event.event().getEventName()).data(event.payload()));
        }
    }

    @Scheduled(fixedDelay = 20_000)
    public void heartbeat() {
        for (Connection connection : all()) {
            connection.offer(SseEmitter.event().comment("heartbeat"));
        }
    }

    @EventListener
    public void revoke(SessionRevoked event) {
        for (Connection connection : forUser(event.userId())) {
            if (connection.sid.equals(event.sid())) {
                connection.close();
            }
        }
    }

    @EventListener(ContextClosedEvent.class)
    public void stop() {
        synchronized (connections) {
            stopping = true;
        }
        all().forEach(Connection::close);
    }

    private List<Connection> forUser(long userId) {
        synchronized (connections) {
            return List.copyOf(connections.getOrDefault(userId, Set.of()));
        }
    }

    private List<Connection> all() {
        synchronized (connections) {
            return connections.values().stream().flatMap(Set::stream).toList();
        }
    }

    SseEmitter emitter(long timeout) {
        return new SseEmitter(timeout);
    }

    private final class Connection {
        private final long userId;
        private final String sid;
        private SseEmitter emitter;
        private final ArrayDeque<SseEmitter.SseEventBuilder> pending = new ArrayDeque<>();
        private boolean active;
        private boolean closed;
        private boolean disposed;
        private boolean draining;

        Connection(long userId, String sid) {
            this.userId = userId;
            this.sid = sid;
        }

        synchronized boolean activate(long timeout) {
            if (closed) {
                return false;
            }
            emitter = emitter(timeout);
            emitter.onTimeout(this::dispose);
            emitter.onCompletion(this::dispose);
            emitter.onError(error -> dispose());
            active = true;
            pending.add(SseEmitter.event().name(NotificationStreamEvent.CONNECTED.getEventName()).data("ok"));
            draining = true;
            return true;
        }

        void offer(SseEmitter.SseEventBuilder item) {
            boolean overflow;
            boolean start = false;
            synchronized (this) {
                if (!active || closed) {
                    return;
                }
                overflow = pending.size() >= MAX_PENDING;
                if (!overflow) {
                    pending.addLast(item);
                    if (!draining) {
                        draining = true;
                        start = true;
                    }
                }
            }
            if (overflow) {
                close();
            } else if (start) {
                schedule();
            }
        }

        void close() {
            boolean start;
            synchronized (this) {
                if (closed) {
                    return;
                }
                closed = true;
                pending.clear();
                start = emitter != null && !draining;
                draining = true;
            }
            remove();
            if (start) {
                schedule();
            }
        }

        void dispose() {
            synchronized (this) {
                closed = true;
                disposed = true;
                pending.clear();
            }
            remove();
        }

        private void remove() {
            synchronized (connections) {
                connections.computeIfPresent(userId, (id, group) -> {
                    group.remove(this);
                    return group.isEmpty() ? null : group;
                });
            }
        }

        private void schedule() {
            try {
                sender.execute(this::drain);
            } catch (RejectedExecutionException ex) {
                log.warn("SSE 发送队列已满，关闭用户 {} 的连接", userId);
                // 当前调用者持有唯一的发送资格，拒收时直接完成关闭。
                close();
                drain();
            }
        }

        private void drain() {
            while (true) {
                SseEmitter.SseEventBuilder next;
                synchronized (this) {
                    if (disposed) {
                        return;
                    }
                    next = pending.pollFirst();
                    if (next == null) {
                        if (!closed) {
                            draining = false;
                            return;
                        }
                        disposed = true;
                    }
                }
                if (next == null) {
                    try {
                        emitter.complete();
                    } catch (RuntimeException ex) {
                        log.warn("关闭用户 {} 的 SSE 连接失败", userId, ex);
                    }
                    return;
                }
                try {
                    emitter.send(next);
                } catch (IOException ex) {
                    // Servlet 容器负责结束发生网络错误的异步响应。
                    dispose();
                    return;
                } catch (RuntimeException ex) {
                    log.warn("向用户 {} 发送 SSE 事件失败", userId, ex);
                    close();
                }
            }
        }
    }
}
