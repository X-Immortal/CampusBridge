package com.campusbridge.core.chat.ws;

import com.campusbridge.core.account.session.SessionAccess;
import com.campusbridge.core.chat.event.ChatDelivery;
import com.campusbridge.core.chat.service.ChatAccess;
import com.campusbridge.core.common.BusinessException;
import com.campusbridge.core.common.event.SessionRevoked;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.ConcurrentWebSocketSessionDecorator;
import org.springframework.web.socket.handler.TextWebSocketHandler;

@Component
@RequiredArgsConstructor
@Slf4j
public class ChatSocket extends TextWebSocketHandler {
    @RequiredArgsConstructor
    private static final class Connection {
        private final ChatTickets.Identity identity;
        private final WebSocketSession socket;
        private boolean active;
    }

    private final Map<Long, Map<String, Connection>> connections = new HashMap<>();
    private final SessionAccess sessions;
    private final ChatAccess access;
    private final ObjectMapper json;

    @Override
    public void afterConnectionEstablished(WebSocketSession session) {
        var identity = (ChatTickets.Identity) session.getAttributes().get("identity");
        session.setTextMessageSizeLimit(1024);
        var connection = new Connection(identity, new ConcurrentWebSocketSessionDecorator(session, 5000, 65536));
        synchronized (connections) {
            // 先登记待验证连接，会话撤销可同时移除正在握手的连接。
            connections.computeIfAbsent(identity.userId(), ignored -> new HashMap<>())
                    .put(session.getId(), connection);
        }
        if (sessionActive(connection)) {
            synchronized (connections) {
                if (registered(connection)) {
                    connection.active = true;
                }
            }
        }
    }

    @Scheduled(fixedDelay = 20_000)
    public void heartbeat() {
        List<Connection> active;
        synchronized (connections) {
            active = connections.values().stream().flatMap(group -> group.values().stream())
                    .filter(connection -> connection.active).toList();
        }
        active.forEach(this::sessionActive);
    }

    private boolean sessionActive(Connection connection) {
        try {
            if (sessions.active(connection.identity.userId(), connection.identity.sid())) {
                return true;
            }
            removeAndClose(connection, CloseStatus.POLICY_VIOLATION);
        } catch (BusinessException ex) {
            log.warn("无法核验私聊会话 {}", connection.socket.getId(), ex);
            removeAndClose(connection, CloseStatus.SERVER_ERROR);
        }
        return false;
    }

    @Override
    protected void handleTextMessage(WebSocketSession socket, TextMessage input) throws IOException {
        Connection caller;
        synchronized (connections) {
            var identity = (ChatTickets.Identity) socket.getAttributes().get("identity");
            caller = connections.getOrDefault(identity.userId(), Map.of()).get(socket.getId());
            if (caller == null || !caller.active) {
                return;
            }
        }
        JsonNode request;
        try {
            request = json.readTree(input.getPayload());
        } catch (JsonProcessingException invalid) {
            send(caller, Map.of("type", "ERROR", "code", "INVALID_SIGNAL"));
            return;
        }
        String type = request.path("type").asText();
        long id = request.path("conversationId").asLong(0);
        if (id <= 0 || (!"PRESENCE".equals(type) && !"TYPING".equals(type))) {
            send(caller, Map.of("type", "ERROR", "code", "INVALID_SIGNAL"));
            return;
        }
        long user = caller.identity.userId();
        try {
            long peer = access.owned(id, user).peer(user);
            access.checkBlocks(user, peer);
            if ("PRESENCE".equals(type)) {
                send(caller, Map.of("type", type, "conversationId", id, "userId", peer,
                        "online", !forUser(peer).isEmpty()));
            } else {
                Object signal = Map.of("type", type, "conversationId", id, "userId", user,
                        "typing", request.path("typing").asBoolean(true));
                forUser(peer).forEach(connection -> send(connection, signal));
            }
        } catch (BusinessException denied) {
            send(caller, Map.of("type", "ERROR", "code", denied.getErrorCode().name()));
        }
    }

    void deliver(ChatDelivery delivery) {
        forUser(delivery.recipient()).forEach(connection -> send(connection, delivery));
    }

    @EventListener
    public void revoke(SessionRevoked event) {
        List<Connection> targets;
        synchronized (connections) {
            targets = connections.getOrDefault(event.userId(), Map.of()).values().stream()
                    .filter(connection -> connection.identity.sid().equals(event.sid())).toList();
            targets.forEach(this::remove);
        }
        targets.forEach(c -> close(c, CloseStatus.POLICY_VIOLATION));
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        var identity = (ChatTickets.Identity) session.getAttributes().get("identity");
        synchronized (connections) {
            Connection connection = connections.getOrDefault(identity.userId(), Map.of()).get(session.getId());
            if (connection != null) {
                remove(connection);
            }
        }
    }

    private void remove(Connection connection) {
        connections.computeIfPresent(connection.identity.userId(), (userId, group) -> {
            group.remove(connection.socket.getId(), connection);
            return group.isEmpty() ? null : group;
        });
    }

    private List<Connection> forUser(long userId) {
        synchronized (connections) {
            return connections.getOrDefault(userId, Map.of()).values().stream()
                    .filter(connection -> connection.active).toList();
        }
    }

    private boolean registered(Connection connection) {
        return connections.getOrDefault(connection.identity.userId(), Map.of())
                .get(connection.socket.getId()) == connection;
    }

    private void send(Connection connection, Object payload) {
        synchronized (connections) {
            if (!connection.active || !registered(connection)) {
                return;
            }
        }
        try {
            connection.socket.sendMessage(new TextMessage(json.writeValueAsBytes(payload)));
        } catch (IOException | RuntimeException e) {
            log.debug("私聊连接发送失败 {}", connection.socket.getId(), e);
            removeAndClose(connection, CloseStatus.SERVER_ERROR);
        }
    }

    private void removeAndClose(Connection connection, CloseStatus reason) {
        synchronized (connections) {
            if (!registered(connection)) {
                return;
            }
            remove(connection);
        }
        close(connection, reason);
    }

    private void close(Connection connection, CloseStatus reason) {
        try {
            connection.socket.close(reason);
        } catch (IOException | RuntimeException e) {
            log.warn("私聊连接关闭失败 {}", connection.socket.getId(), e);
        }
    }
}
