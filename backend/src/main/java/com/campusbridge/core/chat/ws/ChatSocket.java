package com.campusbridge.core.chat.ws;

import com.campusbridge.core.account.service.AuthService;
import com.campusbridge.core.chat.dto.ws.ChatSignalRequest;
import com.campusbridge.core.chat.dto.ws.ChatSignalResponse;
import com.campusbridge.core.chat.enums.ChatSignalType;
import com.campusbridge.core.chat.enums.ChatWsErrorCode;
import com.campusbridge.core.chat.event.ChatDelivery;
import com.campusbridge.core.chat.service.ChatAccess;
import com.campusbridge.core.chat.store.ChatTicketStore.Identity;
import com.campusbridge.core.common.BusinessException;
import com.campusbridge.core.common.ErrorCode;
import com.campusbridge.core.common.event.SessionRevoked;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.MapperFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.ObjectReader;
import java.io.IOException;
import java.time.Instant;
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
@Slf4j
public class ChatSocket extends TextWebSocketHandler {
    @RequiredArgsConstructor
    private static final class Connection {
        private final Identity identity;
        private final WebSocketSession socket;
        private Instant expiresAt;
    }

    private final Map<Long, Map<String, Connection>> connections = new HashMap<>();
    private final AuthService auth;
    private final ChatAccess access;
    private final ObjectMapper json;
    private final ObjectReader signals;

    public ChatSocket(AuthService auth, ChatAccess access, ObjectMapper json) {
        this.auth = auth;
        this.access = access;
        this.json = json;
        // 信令读取器单独配置，严格校验编号、枚举和布尔值。
        this.signals = json.copy()
                .disable(MapperFeature.ALLOW_COERCION_OF_SCALARS)
                .readerFor(ChatSignalRequest.class)
                .with(DeserializationFeature.FAIL_ON_NUMBERS_FOR_ENUMS, DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
                .without(DeserializationFeature.ACCEPT_FLOAT_AS_INT);
    }

    @Override
    public void afterConnectionEstablished(WebSocketSession session) {
        var identity = (Identity) session.getAttributes().get("identity");
        session.setTextMessageSizeLimit(1024);
        var connection = new Connection(identity, new ConcurrentWebSocketSessionDecorator(session, 5000, 65536));
        synchronized (connections) {
            // 先登记待验证连接，会话撤销可同时移除正在握手的连接。
            connections.computeIfAbsent(identity.userId(), ignored -> new HashMap<>())
                    .put(session.getId(), connection);
        }
        try {
            Instant expiresAt = auth.requireActiveSession(identity.sid(), identity.userId());
            synchronized (connections) {
                if (registered(connection)) {
                    connection.expiresAt = expiresAt;
                }
            }
        } catch (BusinessException ex) {
            CloseStatus reason = ex.getErrorCode() == ErrorCode.AUTHENTICATION_REQUIRED
                    ? CloseStatus.POLICY_VIOLATION : CloseStatus.SERVER_ERROR;
            removeAndClose(connection, reason);
        } catch (RuntimeException ex) {
            removeAndClose(connection, CloseStatus.SERVER_ERROR);
            throw ex;
        }
    }

    @Scheduled(fixedDelay = 20_000)
    public void heartbeat() {
        Instant now = Instant.now();
        List<Connection> expired;
        synchronized (connections) {
            expired = connections.values().stream().flatMap(group -> group.values().stream())
                    .filter(connection -> connection.expiresAt != null && !connection.expiresAt.isAfter(now)).toList();
        }
        expired.forEach(connection -> removeAndClose(connection, CloseStatus.POLICY_VIOLATION));
    }

    @Override
    protected void handleTextMessage(WebSocketSession socket, TextMessage input) throws IOException {
        Connection caller;
        synchronized (connections) {
            var identity = (Identity) socket.getAttributes().get("identity");
            caller = connections.getOrDefault(identity.userId(), Map.of()).get(socket.getId());
            if (caller == null || caller.expiresAt == null) {
                return;
            }
        }
        ChatSignalRequest request;
        try {
            request = signals.readValue(input.getPayload());
        } catch (JsonProcessingException invalid) {
            send(caller, new ChatSignalResponse.Error(ChatWsErrorCode.INVALID_SIGNAL));
            return;
        }
        if (request == null) {
            send(caller, new ChatSignalResponse.Error(ChatWsErrorCode.INVALID_SIGNAL));
            return;
        }

        long id = request.conversationId();
        long user = caller.identity.userId();
        try {
            long peer = access.owned(id, user).peer(user);
            access.checkBlocks(user, peer);
            if (request.type() == ChatSignalType.PRESENCE) {
                send(caller, new ChatSignalResponse.Presence(id, peer, !forUser(peer).isEmpty()));
            } else {
                var signal = new ChatSignalResponse.Typing(id, user, request.typing());
                forUser(peer).forEach(connection -> send(connection, signal));
            }
        } catch (BusinessException denied) {
            send(caller, new ChatSignalResponse.Error(ChatWsErrorCode.from(denied.getErrorCode())));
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
        var identity = (Identity) session.getAttributes().get("identity");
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
                    .filter(connection -> connection.expiresAt != null).toList();
        }
    }

    private boolean registered(Connection connection) {
        return connections.getOrDefault(connection.identity.userId(), Map.of())
                .get(connection.socket.getId()) == connection;
    }

    private void send(Connection connection, Object payload) {
        synchronized (connections) {
            if (connection.expiresAt == null || !registered(connection)) {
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
