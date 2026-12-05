package com.campusbridge.core.chat.ws;

import com.campusbridge.core.account.session.SessionAccess;
import com.campusbridge.core.chat.event.ChatDelivery;
import com.campusbridge.core.chat.service.ChatAccess;
import com.campusbridge.core.common.BusinessException;
import com.campusbridge.core.common.event.SessionRevoked;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.ConcurrentWebSocketSessionDecorator;
import org.springframework.web.socket.handler.TextWebSocketHandler;

@Component
@RequiredArgsConstructor
@Slf4j
public class ChatSocket extends TextWebSocketHandler {
    private record Connection(ChatTickets.Identity identity, WebSocketSession socket) {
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
            if (sessions.active(identity.userId(), identity.sid())) {
                connections.computeIfAbsent(identity.userId(), ignored -> new HashMap<>())
                        .put(session.getId(), connection);
                return;
            }
        }
        removeAndClose(connection, CloseStatus.POLICY_VIOLATION);
    }

    @Override
    protected void handleTextMessage(WebSocketSession socket, TextMessage input) throws IOException {
        Connection caller;
        synchronized (connections) {
            var identity = (ChatTickets.Identity) socket.getAttributes().get("identity");
            caller = connections.getOrDefault(identity.userId(), Map.of()).get(socket.getId());
        }
        if (caller == null) {
            return;
        }
        var request = json.readTree(input.getPayload());
        String type = request.path("type").asText();
        long id = request.path("conversationId").asLong(0);
        if (id <= 0 || (!"PRESENCE".equals(type) && !"TYPING".equals(type))) {
            send(caller, Map.of("type", "ERROR", "code", "INVALID_SIGNAL"));
            return;
        }
        long user = caller.identity().userId();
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

    @TransactionalEventListener
    public void deliver(ChatDelivery delivery) {
        forUser(delivery.recipient()).forEach(connection -> send(connection, delivery));
    }

    @EventListener
    public void revoke(SessionRevoked event) {
        List<Connection> targets;
        synchronized (connections) {
            targets = forUser(event.userId()).stream()
                    .filter(c -> c.identity().sid().equals(event.sid()) && c.identity().userId() == event.userId())
                    .toList();
            targets.forEach(c -> afterConnectionClosed(c.socket(), CloseStatus.POLICY_VIOLATION));
        }
        targets.forEach(c -> close(c, CloseStatus.POLICY_VIOLATION));
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        synchronized (connections) {
            var identity = (ChatTickets.Identity) session.getAttributes().get("identity");
            Map<String, Connection> byId = connections.get(identity.userId());
            if (byId != null) {
                byId.remove(session.getId());
                if (byId.isEmpty()) {
                    connections.remove(identity.userId());
                }
            }
        }
    }

    private List<Connection> forUser(long userId) {
        synchronized (connections) {
            return List.copyOf(connections.getOrDefault(userId, Map.of()).values());
        }
    }

    private void send(Connection connection, Object payload) {
        synchronized (connections) {
            var current = connections.getOrDefault(connection.identity().userId(), Map.of());
            if (!current.containsKey(connection.socket().getId())) {
                return;
            }
        }
        try {
            connection.socket().sendMessage(new TextMessage(json.writeValueAsBytes(payload)));
        } catch (IOException | RuntimeException e) {
            log.debug("私聊连接发送失败 {}", connection.socket().getId(), e);
            removeAndClose(connection, CloseStatus.SERVER_ERROR);
        }
    }

    private void removeAndClose(Connection connection, CloseStatus reason) {
        afterConnectionClosed(connection.socket(), reason);
        close(connection, reason);
    }

    private void close(Connection connection, CloseStatus reason) {
        try {
            connection.socket().close(reason);
        } catch (IOException | RuntimeException e) {
            log.warn("私聊连接关闭失败 {}", connection.socket().getId(), e);
        }
    }
}
