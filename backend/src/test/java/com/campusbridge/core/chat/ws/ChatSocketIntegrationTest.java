package com.campusbridge.core.chat.ws;

import com.campusbridge.core.account.enums.UserRole;
import com.campusbridge.core.account.security.JwtTokenIssuer;
import com.campusbridge.core.account.service.AccountAdminService;
import com.campusbridge.core.account.service.RefreshSessions;
import com.campusbridge.core.chat.service.ChatTicketService;
import com.campusbridge.core.chat.dto.request.CreateConversationRequest;
import com.campusbridge.core.chat.dto.request.SendMessageRequest;
import com.campusbridge.core.chat.service.ConversationService;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.net.URI;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.net.http.WebSocket;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.support.TransactionTemplate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
@EnabledIfEnvironmentVariable(named = "CAMPUSBRIDGE_TEST_MYSQL_URL", matches = ".+")
@EnabledIfEnvironmentVariable(named = "CAMPUSBRIDGE_TEST_REDIS_PORT", matches = ".+")
class ChatSocketIntegrationTest {
    @LocalServerPort int port;
    @Autowired private ChatTicketService tickets;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private ConversationService chats;
    @Autowired private JwtTokenIssuer tokens;
    @Autowired private TransactionTemplate transactions;
    @Autowired private ObjectMapper json;
    @Autowired private RefreshSessions sessions;
    @Autowired private AccountAdminService accounts;
    @Autowired private ChatSocket socketHandler;
    @Autowired private StringRedisTemplate redis;
    @Autowired @Qualifier("chatDeliveries") private ThreadPoolTaskExecutor chatDeliveries;
    @Autowired @Qualifier("notificationWrites") private ThreadPoolTaskExecutor notificationWrites;
    private final HttpClient http = HttpClient.newHttpClient();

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
        long id = chats.createConversation(a, new CreateConversationRequest(b, null, null)).id();
        var alice = new Frames();
        var bob = new Frames();
        var deviceA = sessions.open(a);
        var deviceB = sessions.open(b);
        var aliceSocket = connect(a, deviceA.sid(), alice);
        var bobSocket = connect(b, deviceB.sid(), bob);
        var bearer = tokens.issueAccessToken(a, UserRole.USER, true, deviceA.sid());
        var stream = http.sendAsync(request("/api/v1/notifications/stream")
                .header("Authorization", "Bearer " + bearer).GET().build(), HttpResponse.BodyHandlers.ofInputStream())
                .get(5, TimeUnit.SECONDS);
        assertThat(stream.statusCode()).isEqualTo(200);
        assertThat(stream.headers().firstValue("Cache-Control")).contains("no-store");
        assertThat(stream.headers().firstValue("X-Accel-Buffering")).contains("no");
        try (InputStream body = stream.body()) {
            for (String invalid : new String[]{
                    "{",
                    "null",
                    "{\"type\":0,\"conversationId\":1}",
                    "{\"type\":\"0\",\"conversationId\":1}",
                    "{\"type\":\"ERROR\",\"conversationId\":1}",
                    "{\"type\":\"PRESENCE\",\"conversationId\":\"1\"}",
                    "{\"type\":\"PRESENCE\",\"conversationId\":1.5}",
                    "{\"type\":\"PRESENCE\",\"conversationId\":-1}",
                    "{\"type\":\"PRESENCE\",\"conversationId\":9223372036854775808}",
                    "{\"type\":\"TYPING\",\"conversationId\":1,\"typing\":\"false\"}"}) {
                bobSocket.sendText(invalid, true).join();
                var error = json.readTree(bob.next());
                assertThat(error.path("type").asText()).isEqualTo("ERROR");
                assertThat(error.path("code").asText()).isEqualTo("INVALID_SIGNAL");
            }
            bobSocket.sendText("{\"type\":\"PRESENCE\",\"conversationId\":" + Long.MAX_VALUE + "}", true).join();
            var denied = json.readTree(bob.next());
            assertThat(denied.path("type").asText()).isEqualTo("ERROR");
            assertThat(denied.path("code").asText()).isEqualTo("CONVERSATION_NOT_FOUND");

            bobSocket.sendText("{\"type\":\"PRESENCE\",\"conversationId\":" + id + "}", true).join();
            var presence = json.readTree(bob.next());
            assertThat(presence.path("type").asText()).isEqualTo("PRESENCE");
            assertThat(presence.path("online").asBoolean()).isTrue();
            bobSocket.sendText("{\"type\":\"TYPING\",\"conversationId\":" + id + "}", true).join();
            var typing = json.readTree(alice.next());
            assertThat(typing.path("type").asText()).isEqualTo("TYPING");
            assertThat(typing.path("typing").asBoolean()).isTrue();
            bobSocket.sendText("{\"type\":\"TYPING\",\"conversationId\":" + id + ",\"typing\":false}", true).join();
            assertThat(json.readTree(alice.next()).path("typing").asBoolean()).isFalse();
            transactions.executeWithoutResult(status -> {
                send(a, id, "rolled back");
                status.setRollbackOnly();
            });
            long msg = send(a, id, "delivered");
            var delivery = json.readTree(bob.next());
            assertThat(delivery.path("type").asText()).isEqualTo("MESSAGE");
            assertThat(delivery.path("messageId").asLong()).isEqualTo(msg);
            long reply = send(b, id, "reply");
            var frames = List.of(json.readTree(alice.next()), json.readTree(alice.next()));
            assertThat(frames).extracting(frame -> frame.path("type").asText())
                    .containsExactlyInAnyOrder("READ", "MESSAGE");
            assertThat(frames).allSatisfy(frame -> assertThat(frame.path("messageId").asLong()).isEqualTo(reply));
            assertThat(chats.markAllConversationsRead(b).updatedCount()).isZero();
            var remaining = CompletableFuture.supplyAsync(() -> {
                try {
                    return new String(body.readAllBytes(), StandardCharsets.UTF_8);
                } catch (java.io.IOException ex) {
                    throw new java.io.UncheckedIOException(ex);
                }
            });
            var csrf = http.send(request("/api/v1/auth/csrf").GET().build(), HttpResponse.BodyHandlers.ofString());
            String token = json.readTree(csrf.body()).path("data").asText();
            String cookies = "XSRF-TOKEN=" + token + "; CB-REFRESH=" + deviceA.cookie();
            var logout = http.send(request("/api/v1/auth/logout").header("Cookie", cookies)
                    .header("X-XSRF-TOKEN", token).POST(HttpRequest.BodyPublishers.noBody()).build(),
                    HttpResponse.BodyHandlers.discarding());
            assertThat(logout.statusCode()).isEqualTo(200);
            assertThat(remaining.get(5, TimeUnit.SECONDS)).contains("connected");
            assertThat(alice.closed.get(5, TimeUnit.SECONDS)).isEqualTo(1008);
            bobSocket.sendText("{\"type\":\"PRESENCE\",\"conversationId\":" + id + "}", true).join();
            assertThat(json.readTree(bob.next()).path("online").asBoolean()).isFalse();
            assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM messages WHERE conversation_id=?", Long.class, id))
                    .isEqualTo(2);
        } finally {
            aliceSocket.abort();
            bobSocket.abort();
            sessions.logout(deviceB.cookie());
        }
    }

    @Test
    void disablingAnAccountClosesReminderStreamAndChatSocketAcrossDevices() throws Exception {
        long user = user();
        var chatSession = sessions.open(user);
        var streamSession = sessions.open(user);
        var frames = new Frames();
        var socket = connect(user, chatSession.sid(), frames);
        try {
            String bearer = tokens.issueAccessToken(user, UserRole.USER, false, streamSession.sid());
            var stream = http.sendAsync(request("/api/v1/notifications/stream")
                            .header("Authorization", "Bearer " + bearer).GET().build(),
                    HttpResponse.BodyHandlers.ofInputStream()).get(5, TimeUnit.SECONDS);
            assertThat(stream.statusCode()).isEqualTo(200);
            try (InputStream body = stream.body()) {
                var remaining = CompletableFuture.supplyAsync(() -> {
                    try {
                        return new String(body.readAllBytes(), StandardCharsets.UTF_8);
                    } catch (java.io.IOException ex) {
                        throw new UncheckedIOException(ex);
                    }
                });
                accounts.disable(user, 1, "测试断开");
                assertThat(sessions.active(user, chatSession.sid())).isFalse();
                assertThat(sessions.active(user, streamSession.sid())).isFalse();
                assertThat(frames.closed.get(5, TimeUnit.SECONDS)).isEqualTo(1008);
                assertThat(remaining.get(5, TimeUnit.SECONDS)).contains("connected");
            }
        } finally {
            socket.abort();
        }
    }

    @Test
    void heartbeatClosesSocketAfterSessionExpires() throws Exception {
        long user = user();
        var device = sessions.open(user);
        var frames = new Frames();
        String sessionKey = "cb:auth:{" + user + "}:session:" + device.sid();
        assertThat(redis.expire(sessionKey, Duration.ofSeconds(5))).isTrue();
        var socket = connect(user, device.sid(), frames);
        try {
            long conversation = chats.createConversation(user,
                    new CreateConversationRequest(user(), null, null)).id();
            socket.sendText("{\"type\":\"PRESENCE\",\"conversationId\":" + conversation + "}", true).join();
            assertThat(json.readTree(frames.next()).path("type").asText()).isEqualTo("PRESENCE");
            assertThat(redis.delete(sessionKey)).isTrue();
            socketHandler.heartbeat();
            assertThat(frames.closed).isNotDone();
            await().atMost(Duration.ofSeconds(7)).until(() -> {
                socketHandler.heartbeat();
                return frames.closed.isDone();
            });
            assertThat(frames.closed.get(5, TimeUnit.SECONDS)).isEqualTo(1008);
        } finally {
            socket.abort();
        }
    }

    @Test
    void saturatedCommitListenersPreserveSuccessfulHttpWrites() throws Exception {
        long sender = user();
        long receiver = user();
        long id = chats.createConversation(sender, new CreateConversationRequest(receiver, null, null)).id();
        var device = sessions.open(sender);
        String access = tokens.issueAccessToken(sender, UserRole.USER, true, device.sid());
        String title = UUID.randomUUID().toString();
        jdbc.update("INSERT INTO posts(author_id,title,content,status) VALUES(?, ?, ?, "
                + "'PUBLISHED')", receiver, title, "示例正文");
        long post = jdbc.queryForObject("SELECT id FROM posts WHERE title=?", Long.class, title);
        var release = new CountDownLatch(1);
        try {
            fill(chatDeliveries, release);
            fill(notificationWrites, release);
            var sent = postJson("/api/v1/conversations/" + id + "/messages", access,
                    """
                    {"content":"排队时发送","context":{"type":"POST","id":%d}}
                    """.formatted(post));
            assertThat(sent.statusCode()).as(sent.body()).isEqualTo(201);
            var sentMessage = json.readTree(sent.body()).path("data");
            assertThat(sentMessage.path("contextType").asText()).isEqualTo("POST");
            assertThat(sentMessage.path("contextId").asLong()).isEqualTo(post);
            var reply = postJson("/api/v1/posts/" + post + "/replies", access, "{\"content\":\"排队时回复\"}");
            assertThat(reply.statusCode()).as(reply.body()).isEqualTo(201);
            assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM messages WHERE conversation_id=?", Long.class, id))
                    .isOne();
            assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM replies WHERE post_id=?", Long.class, post)).isOne();
        } finally {
            release.countDown();
            sessions.logout(device.cookie());
        }
    }

    @Test
    void blockReturnsStructuredStatusAndDeleteHasNoBody() throws Exception {
        long sender = user();
        long blocked = user();
        var device = sessions.open(sender);
        String bearer = "Bearer " + tokens.issueAccessToken(sender, UserRole.USER, true, device.sid());
        try {
            var created = http.send(request("/api/v1/blocks/" + blocked).header("Authorization", bearer)
                    .POST(HttpRequest.BodyPublishers.noBody()).build(), HttpResponse.BodyHandlers.ofString());
            assertThat(created.statusCode()).isEqualTo(200);
            assertThat(json.readTree(created.body()).path("data").path("blocked").asBoolean()).isTrue();
            var listed = http.send(request("/api/v1/blocks").header("Authorization", bearer).GET().build(),
                    HttpResponse.BodyHandlers.ofString());
            assertThat(json.readTree(listed.body()).path("data").path(0).path("blockedId").asLong())
                    .isEqualTo(blocked);
            var deleted = http.send(request("/api/v1/blocks/" + blocked).header("Authorization", bearer)
                    .DELETE().build(), HttpResponse.BodyHandlers.ofString());
            assertThat(deleted.statusCode()).isEqualTo(204);
            assertThat(deleted.body()).isEmpty();
        } finally {
            sessions.logout(device.cookie());
        }
    }

    private HttpResponse<String> postJson(String path, String token, String body) throws Exception {
        return http.send(request(path).header("Authorization", "Bearer " + token)
                .header("Content-Type", "application/json").POST(HttpRequest.BodyPublishers.ofString(body)).build(),
                HttpResponse.BodyHandlers.ofString());
    }

    private void fill(ThreadPoolTaskExecutor executor, CountDownLatch release) {
        var pool = executor.getThreadPoolExecutor();
        int slots = pool.getMaximumPoolSize() + pool.getQueue().remainingCapacity();
        for (int i = 0; i <= slots; i++) {
            try {
                executor.execute(() -> {
                    try {
                        release.await();
                    } catch (InterruptedException ex) {
                        Thread.currentThread().interrupt();
                    }
                });
            } catch (RejectedExecutionException full) {
                assertThat(pool.getQueue().remainingCapacity()).isZero();
                return;
            }
        }
        throw new AssertionError("expected the bounded executor to reject additional tasks");
    }

    private HttpRequest.Builder request(String path) {
        return HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path)).timeout(Duration.ofSeconds(10));
    }

    private WebSocket connect(long userId, String sid, Frames listener) throws Exception {
        URI uri = URI.create("ws://127.0.0.1:" + port + "/api/v1/ws/chat?ticket=" + tickets.issue(userId, sid));
        return HttpClient.newHttpClient().newWebSocketBuilder().buildAsync(uri, listener).get(5, TimeUnit.SECONDS);
    }

    private long send(long user, long id, String content) {
        return chats.sendMessage(user, id, new SendMessageRequest(content, null)).id();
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
