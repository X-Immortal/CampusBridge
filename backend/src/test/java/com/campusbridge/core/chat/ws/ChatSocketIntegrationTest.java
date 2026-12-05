package com.campusbridge.core.chat.ws;

import com.campusbridge.core.account.session.SessionAccess;
import com.campusbridge.core.chat.dto.request.CreateConversationRequest;
import com.campusbridge.core.chat.dto.request.SendMessageRequest;
import com.campusbridge.core.chat.enums.MessageType;
import com.campusbridge.core.chat.service.ConversationService;
import com.campusbridge.core.common.event.SessionRevoked;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.WebSocket;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.support.TransactionTemplate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
@EnabledIfEnvironmentVariable(named = "CAMPUSBRIDGE_TEST_MYSQL_URL", matches = ".+")
@EnabledIfEnvironmentVariable(named = "CAMPUSBRIDGE_TEST_REDIS_PORT", matches = ".+")
class ChatSocketIntegrationTest {
    @LocalServerPort int port;
    @Autowired private ChatTickets tickets;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private ConversationService chats;
    @Autowired private ApplicationEventPublisher events;
    @Autowired private TransactionTemplate transactions;
    @Autowired private ObjectMapper json;
    @MockitoBean private SessionAccess sessions;

    @DynamicPropertySource
    static void mysql(DynamicPropertyRegistry props) {
        props.add("spring.datasource.driver-class-name", () -> "com.mysql.cj.jdbc.Driver");
        props.add("spring.datasource.url", () -> System.getenv("CAMPUSBRIDGE_TEST_MYSQL_URL"));
        props.add("spring.datasource.username", () -> System.getenv("CAMPUSBRIDGE_TEST_MYSQL_USER"));
        props.add("spring.datasource.password", () -> System.getenv("CAMPUSBRIDGE_TEST_MYSQL_PASSWORD"));
    }

    @Test
    void nativeSocketsDeliverOnlyCommittedMessagesReadReceiptsAndEphemeralSignals() throws Exception {
        assertThat(jdbc.queryForObject("SELECT DATABASE()", String.class)).endsWith("_test");
        long a = user();
        long b = user();
        long id = chats.createConversation(a, new CreateConversationRequest(b, null, null, null)).getId();
        var alice = new Frames();
        var bob = new Frames();
        var aliceSocket = connect(a, "alice", alice);
        var bobSocket = connect(b, "bob", bob);
        try {
            bobSocket.sendText("{\"type\":\"PRESENCE\",\"conversationId\":" + id + "}", true).join();
            assertThat(json.readTree(bob.next()).path("online").asBoolean()).isTrue();
            bobSocket.sendText("{\"type\":\"TYPING\",\"conversationId\":" + id + "}", true).join();
            assertThat(json.readTree(alice.next()).path("type").asText()).isEqualTo("TYPING");
            transactions.executeWithoutResult(status -> {
                send(a, id, "rolled back");
                status.setRollbackOnly();
            });
            long msg = send(a, id, "delivered");
            assertThat(json.readTree(bob.next()).path("messageId").asLong()).isEqualTo(msg);
            chats.markConversationRead(b, id);
            var receipt = json.readTree(alice.next());
            assertThat(receipt.path("type").asText()).isEqualTo("READ");
            assertThat(receipt.path("messageId").asLong()).isEqualTo(msg);
            events.publishEvent(new SessionRevoked(a, "alice"));
            assertThat(alice.closed.get(5, TimeUnit.SECONDS)).isEqualTo(1008);
            bobSocket.sendText("{\"type\":\"PRESENCE\",\"conversationId\":" + id + "}", true).join();
            assertThat(json.readTree(bob.next()).path("online").asBoolean()).isFalse();
            assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM messages WHERE conversation_id=?", Long.class, id))
                    .isOne();
        } finally {
            aliceSocket.abort();
            bobSocket.abort();
        }
    }

    private WebSocket connect(long userId, String sid, Frames listener) throws Exception {
        when(sessions.active(userId, sid)).thenReturn(true);
        URI uri = URI.create("ws://127.0.0.1:" + port + "/ws/chat?ticket=" + tickets.issue(userId, sid));
        return HttpClient.newHttpClient().newWebSocketBuilder().buildAsync(uri, listener).get(5, TimeUnit.SECONDS);
    }

    private long send(long user, long id, String content) {
        return chats.sendMessage(user, id, new SendMessageRequest(MessageType.TEXT, content, null, null),
                List.of()).getId();
    }

    private long user() {
        String email = UUID.randomUUID() + "@example.test";
        jdbc.update("INSERT INTO users(email,password_hash) VALUES(?,'fixture')", email);
        return jdbc.queryForObject("SELECT id FROM users WHERE email=?", Long.class, email);
    }

    private static class Frames implements WebSocket.Listener {
        private final BlockingQueue<String> queue = new LinkedBlockingQueue<>();
        private final CompletableFuture<Integer> closed = new CompletableFuture<>();
        private final StringBuilder text = new StringBuilder();

        @Override
        public CompletionStage<?> onText(WebSocket socket, CharSequence data, boolean last) {
            text.append(data);
            if (last) {
                queue.add(text.toString());
                text.setLength(0);
            }
            socket.request(1);
            return null;
        }

        @Override
        public CompletionStage<?> onClose(WebSocket socket, int code, String reason) {
            closed.complete(code);
            return null;
        }

        String next() throws InterruptedException {
            String frame = queue.poll(5, TimeUnit.SECONDS);
            assertThat(frame).as("expected a WebSocket frame").isNotNull();
            return frame;
        }
    }
}
