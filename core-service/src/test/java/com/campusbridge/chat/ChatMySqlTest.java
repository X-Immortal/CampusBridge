package com.campusbridge.chat;

import com.campusbridge.chat.dto.request.CreateConversationRequest;
import com.campusbridge.chat.dto.request.SendMessageRequest;
import com.campusbridge.chat.service.BlockService;
import com.campusbridge.chat.service.ConversationService;
import com.campusbridge.chat.spi.MessageReportHandler;
import com.campusbridge.common.error.BusinessException;
import com.campusbridge.common.error.ErrorCode;
import java.util.Base64;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.support.TransactionTemplate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@ActiveProfiles("test")
@EnabledIfEnvironmentVariable(named = "CAMPUSBRIDGE_TEST_MYSQL_URL", matches = ".+")
class ChatMySqlTest {
    @Autowired private ConversationService chat;
    @Autowired private BlockService blocks;
    @Autowired private MessageReportHandler reports;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private TransactionTemplate transactions;
    private long a;
    private long b;
    private long outsider;

    @DynamicPropertySource
    static void mysql(DynamicPropertyRegistry props) {
        props.add("spring.datasource.driver-class-name", () -> "com.mysql.cj.jdbc.Driver");
        props.add("spring.datasource.url", () -> System.getenv("CAMPUSBRIDGE_TEST_MYSQL_URL"));
        props.add("spring.datasource.username", () -> System.getenv("CAMPUSBRIDGE_TEST_MYSQL_USER"));
        props.add("spring.datasource.password", () -> System.getenv("CAMPUSBRIDGE_TEST_MYSQL_PASSWORD"));
    }

    @BeforeEach
    void createUsers() {
        assertThat(jdbc.queryForObject("SELECT DATABASE()", String.class)).endsWith("_test");
        a = user();
        b = user();
        outsider = user();
    }

    @Test
    void simultaneousOpensAndSendsShareRowsAndIndependentCursors() throws Exception {
        var pool = Executors.newFixedThreadPool(2);
        long id;
        try {
            var start = new CountDownLatch(1);
            var first = pool.submit(() -> {
                start.await();
                return open(a, b);
            });
            var second = pool.submit(() -> {
                start.await();
                return open(b, a);
            });
            start.countDown();
            id = first.get(10, TimeUnit.SECONDS);
            assertThat(second.get(10, TimeUnit.SECONDS)).isEqualTo(id);
            var sentA = pool.submit(() -> send(a, id, "one"));
            var sentB = pool.submit(() -> send(b, id, "two"));
            sentA.get(10, TimeUnit.SECONDS);
            sentB.get(10, TimeUnit.SECONDS);
        } finally {
            pool.shutdownNow();
        }
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM messages WHERE conversation_id=?", Long.class, id))
                .isEqualTo(2);
        long lastSender = jdbc.queryForObject(
                "SELECT sender_id FROM messages WHERE conversation_id=? ORDER BY id DESC LIMIT 1", Long.class, id);
        long peer = lastSender == a ? b : a;
        assertThat(chat.getUnreadSummary(lastSender).unreadCount()).isZero();
        assertThat(chat.getUnreadSummary(peer).unreadCount()).isOne();
        var oldest = chat.listMessages(peer, id, null, 0L, 1);
        assertThat(oldest.hasMore()).isTrue();
        var newest = chat.listMessages(peer, id, null, oldest.items().get(0).id(), 2);
        assertThat(newest.hasMore()).isFalse();
        assertThat(chat.getUnreadSummary(peer).unreadCount()).isZero();
        assertThat(chat.listConversations(peer, 1, 2).items().get(0).peerUserId()).isEqualTo(lastSender);
        assertThat(chat.markConversationRead(peer, id).lastReadMessageId()).isEqualTo(newest.items().get(0).id());
        assertThatThrownBy(() -> chat.listMessages(outsider, id, null, null, 1))
                .isInstanceOf(BusinessException.class);
    }

    @Test
    void readingConversationDetailsPreservesTheReadWatermark() {
        long id = open(a, b);
        send(a, id, "incoming");
        var detail = chat.getConversation(b, id);
        assertThat(detail.peerUserId()).isEqualTo(a);
        assertThat(detail.peerAvatarUrl()).isNull();
        assertThat(detail.lastReadMessageId()).isZero();
        assertThat(detail.unreadCount()).isOne();
        assertThat(chat.getUnreadSummary(b).unreadCount()).isOne();
        assertThatThrownBy(() -> chat.getConversation(outsider, id))
                .isInstanceOfSatisfying(BusinessException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.CONVERSATION_NOT_FOUND));
    }

    @Test
    void readAllAdvancesConversationsWithUnreadMessages() {
        long id = open(a, b);
        send(a, id, "only outgoing");
        assertThat(chat.markAllConversationsRead(a).updatedCount()).isZero();
        assertThat(chat.markAllConversationsRead(b).updatedCount()).isOne();
        assertThat(chat.getUnreadSummary(b).unreadCount()).isZero();
    }

    @Test
    void sendingClearsPeerUnreadAndReadAllIncludesEarlierIncomingMessages() {
        long id = open(a, b);
        send(a, id, "incoming");
        assertThat(chat.getUnreadSummary(b).unreadCount()).isOne();
        send(b, id, "reply");
        assertThat(chat.getUnreadSummary(b).unreadCount()).isZero();
        assertThat(chat.markAllConversationsRead(b).updatedCount()).isZero();

        // Older conversation rows may still have a watermark preceding their own latest message.
        jdbc.update("UPDATE conversation_participants SET last_read_message_id=0 WHERE conversation_id=? AND user_id=?",
                id, b);
        assertThat(chat.getUnreadSummary(b).unreadCount()).isOne();
        assertThat(chat.markAllConversationsRead(b).updatedCount()).isOne();
        assertThat(chat.getUnreadSummary(b).unreadCount()).isZero();
    }

    @Test
    void blockPreventsWritesInEitherDirectionButPreservesHistory() {
        long id = open(a, b);
        send(a, id, "before block");
        blocks.blockUser(b, a);
        assertThatThrownBy(() -> open(a, b)).isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> send(b, id, "blocked")).isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> send(a, id, "blocked")).isInstanceOf(BusinessException.class);
        assertThat(chat.listMessages(b, id, null, null, 10).items()).hasSize(1);
        blocks.unblockUser(b, a);
        send(a, id, "unblocked");
        assertThat(chat.getUnreadSummary(b).unreadCount()).isOne();
    }

    @Test
    void blockBeforeFirstChatDoesNotExposeAConversationUntilBothParticipantsAreRegistered() {
        assertThat(blocks.blockUser(a, b).blocked()).isTrue();
        long reserved = jdbc.queryForObject("SELECT id FROM conversations WHERE user_a_id=? AND user_b_id=?",
                Long.class, Math.min(a, b), Math.max(a, b));
        assertThat(chat.listConversations(a, 1, 20).items()).isEmpty();
        assertThat(chat.listConversations(b, 1, 20).items()).isEmpty();
        assertThatThrownBy(() -> chat.listMessages(a, reserved, null, null, 10))
                .isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> open(b, a))
                .isInstanceOfSatisfying(BusinessException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.CONVERSATION_BLOCKED));

        blocks.unblockUser(a, b);
        assertThat(open(b, a)).isEqualTo(reserved);
        assertThat(chat.getConversation(b, reserved).peerUserId()).isEqualTo(a);
        assertThat(chat.listConversations(a, 1, 20).total()).isZero();
        assertThat(chat.listConversations(b, 1, 20).total()).isZero();
        send(b, reserved, "你好");
        assertThat(chat.listConversations(a, 1, 20).items()).hasSize(1);
        assertThat(chat.listConversations(b, 1, 20).items()).hasSize(1);
    }

    @Test
    void pendingBlockAndConcurrentSendSerializeOnTheConversationRow() {
        long id = open(a, b);
        var sending = new CountDownLatch(1);
        var pool = Executors.newSingleThreadExecutor();
        try {
            Future<?> sent = transactions.execute(status -> {
                blocks.blockUser(b, a);
                Future<?> write = pool.submit(() -> {
                    sending.countDown();
                    send(a, id, "不能穿过尚未提交的拉黑");
                });
                try {
                    assertThat(sending.await(5, TimeUnit.SECONDS)).isTrue();
                    assertThat(write.isDone()).isFalse();
                } catch (InterruptedException ex) {
                    Thread.currentThread().interrupt();
                    throw new AssertionError(ex);
                }
                return write;
            });
            assertThatThrownBy(() -> sent.get(5, TimeUnit.SECONDS)).getCause()
                    .isInstanceOfSatisfying(BusinessException.class,
                            ex -> assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.CONVERSATION_BLOCKED));
            assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM messages WHERE conversation_id=?", Long.class, id))
                    .isZero();
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    void privateImageAndReportSnapshotAreScopedToTheConversation() throws Exception {
        long id = open(a, b);
        byte[] png = Base64.getDecoder().decode(
                "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8/x8AAwMCAO+aK1cAAAAASUVORK5CYII=");
        for (int i = 0; i < 6; i++) {
            send(b, id, "previous " + i);
        }
        var image = chat.sendImageMessage(a, id, new MockMultipartFile("file", "chat.png", "image/png", png), null);
        for (int i = 0; i < 6; i++) {
            send(a, id, "following " + i);
        }
        assertThat(chat.readImage(b, id, image.id()).toResponse().getBody().getContentAsByteArray()).isEqualTo(png);
        assertThatThrownBy(() -> chat.readImage(outsider, id, image.id())).isInstanceOf(BusinessException.class);
        var evidence = reports.snapshot(image.id(), b);
        assertThat(evidence.ownerId()).isEqualTo(a);
        assertThat(evidence.fileIds()).containsExactly(image.fileId());
        assertThat((List<?>) evidence.content().get("messages")).hasSize(9);
        assertThatThrownBy(() -> reports.snapshot(image.id(), outsider)).isInstanceOf(BusinessException.class);
    }

    private long open(long user, long peer) {
        return chat.createConversation(user, new CreateConversationRequest(peer, null, null)).id();
    }

    private void send(long user, long id, String text) {
        chat.sendMessage(user, id, new SendMessageRequest(text, null));
    }

    private long user() {
        String email = UUID.randomUUID() + "@example.test";
        jdbc.update("INSERT INTO users(email,password_hash) VALUES(?,'fixture')", email);
        return jdbc.queryForObject("SELECT id FROM users WHERE email=?", Long.class, email);
    }
}
