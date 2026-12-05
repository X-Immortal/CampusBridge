package com.campusbridge.core.notification.stream;

import com.campusbridge.core.account.session.SessionAccess;
import com.campusbridge.core.common.BusinessException;
import com.campusbridge.core.common.ErrorCode;
import com.campusbridge.core.common.event.SessionRevoked;
import com.campusbridge.core.notification.event.NotificationChanged;
import java.io.IOException;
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
public class NotificationStreams {
    private static final int MAX_PENDING = 64;
    private final Map<Long, Set<Connection>> connections = new HashMap<>();
    private final SessionAccess sessions;
    private final Executor sender;
    private boolean stopping;

    public NotificationStreams(SessionAccess sessions, @Qualifier("notificationSends") Executor sender) {
        this.sessions = sessions;
        this.sender = sender;
    }

    public SseEmitter open(long userId, String sid) {
        Connection connection = new Connection(userId, sid);
        synchronized (connections) {
            if (sid == null || stopping) {
                throw new BusinessException(ErrorCode.AUTHENTICATION_REQUIRED);
            }
            connections.computeIfAbsent(userId, ignored -> new HashSet<>()).add(connection);
        }
        try {
            // 登记后复查，可捕获过滤器认证与建立长连接之间发生的会话撤销。
            if (!sessions.active(userId, sid) || !connection.activate()) {
                throw new BusinessException(ErrorCode.AUTHENTICATION_REQUIRED);
            }
            connection.offer(SseEmitter.event().name("connected").data("ok"));
            return connection.emitter;
        } catch (RuntimeException ex) {
            connection.close();
            throw ex;
        }
    }

    @TransactionalEventListener
    public void changed(NotificationChanged event) {
        for (Connection connection : forUser(event.receiverId())) {
            connection.offer(SseEmitter.event().name(event.event()).data(event.payload()));
        }
    }

    @Scheduled(fixedDelay = 20_000)
    public void heartbeat() {
        for (Connection connection : all()) {
            try {
                if (sessions.active(connection.userId, connection.sid)) {
                    connection.offer(SseEmitter.event().comment("heartbeat"));
                } else {
                    connection.close();
                }
            } catch (RuntimeException ex) {
                log.warn("无法核验用户 {} 的通知流会话", connection.userId, ex);
                connection.close();
            }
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

    SseEmitter emitter() {
        return new SseEmitter(0L);
    }

    private final class Connection {
        private final long userId;
        private final String sid;
        private final SseEmitter emitter = emitter();
        private final ArrayDeque<SseEmitter.SseEventBuilder> pending = new ArrayDeque<>();
        private boolean active;
        private boolean closed;
        private boolean sending;

        Connection(long userId, String sid) {
            this.userId = userId;
            this.sid = sid;
            emitter.onTimeout(this::close);
            emitter.onCompletion(this::close);
            emitter.onError(error -> close());
        }

        synchronized boolean activate() {
            active = !closed;
            return active;
        }

        void offer(SseEmitter.SseEventBuilder item) {
            synchronized (this) {
                if (!active || closed) {
                    return;
                }
                if (pending.size() < MAX_PENDING) {
                    pending.addLast(item);
                    if (sending) {
                        return;
                    }
                    sending = true;
                    try {
                        sender.execute(this::drain);
                        return;
                    } catch (RejectedExecutionException ex) {
                        log.warn("SSE 发送队列已满，关闭用户 {} 的连接", userId);
                    }
                }
            }
            close();
        }

        private void drain() {
            try {
                while (true) {
                    SseEmitter.SseEventBuilder next;
                    synchronized (this) {
                        next = pending.pollFirst();
                        if (closed || next == null) {
                            sending = false;
                            return;
                        }
                    }
                    emitter.send(next);
                }
            } catch (IOException | RuntimeException ex) {
                close();
            }
        }

        void close() {
            synchronized (this) {
                if (closed) {
                    return;
                }
                closed = true;
                pending.clear();
            }
            synchronized (connections) {
                connections.computeIfPresent(userId, (id, group) -> {
                    group.remove(this);
                    return group.isEmpty() ? null : group;
                });
            }
            try {
                emitter.complete();
            } catch (RuntimeException ex) {
                log.warn("关闭用户 {} 的 SSE 连接失败", userId, ex);
            }
        }
    }
}
