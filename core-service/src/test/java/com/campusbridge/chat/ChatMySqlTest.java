package com.campusbridge.chat;

import com.campusbridge.chat.dto.MessageInput;
import com.campusbridge.chat.dto.MessagePart;
import com.campusbridge.chat.dto.request.CreateConversationRequest;
import com.campusbridge.chat.dto.request.SendMessageRequest;
import com.campusbridge.chat.service.BlockService;
import com.campusbridge.chat.service.ConversationService;
import com.campusbridge.chat.spi.MessageReportHandler;
import com.campusbridge.common.error.BusinessException;
import com.campusbridge.common.error.ErrorCode;
import com.campusbridge.common.error.FieldValidationException;
import com.campusbridge.file.task.FileCleanup;
import com.campusbridge.support.MySqlTestSupport;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.multipart.MultipartFile;

import static com.campusbridge.support.BusinessAssertions.assertRejected;
import static com.campusbridge.support.ConcurrentActions.callTogether;
import static com.campusbridge.support.ConcurrentActions.runTogether;
import static com.campusbridge.support.TestIds.uid;
import static com.campusbridge.support.TestImages.png;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ChatMySqlTest extends MySqlTestSupport {
    @Autowired private ConversationService chat;
    @Autowired private FileCleanup cleanup;
    @Autowired private BlockService blocks;
    @Autowired private MessageReportHandler reports;
    @Autowired private TransactionTemplate transactions;
    private UUID a;
    private UUID b;
    private UUID outsider;

    @BeforeEach
    void createUsers() {
        a = insertUser();
        b = insertUser();
        outsider = insertUser();
    }

    @Test
    void inlineReferencesKeepOrderWithoutCopyingTitlesIntoPreviews() {
        var parts = List.<MessageInput>of(new MessagePart.Text("请看"), new MessagePart.Task(uid(1)),
                new MessagePart.Post(uid(2)), new MessagePart.User(b), new MessagePart.Reply(uid(2), uid(3)));
        UUID id = chat.createConversation(a, new CreateConversationRequest(b, parts)).id();
        assertThat(chat.listMessages(b, id, null, null, 10).items().get(0).content()).isEqualTo(parts);
        assertThat(chat.getConversation(b, id).lastMessagePreview()).isEqualTo("请看[任务][帖子][同学][回复]");
        var longMessage = new SendMessageRequest(List.of(new MessagePart.Text("字".repeat(2000)), parts.get(1)));
        assertThatThrownBy(() -> chat.sendMessage(a, id, longMessage, List.of()))
                .isInstanceOf(FieldValidationException.class);
    }

    @Test
    void simultaneousOpensAndSendsShareRowsAndIndependentCursors() throws Exception {
        var conversations = callTogether(() -> open(a, b), () -> open(b, a));
        UUID id = conversations.get(0);
        assertThat(conversations.get(1)).isEqualTo(id);
        runTogether(() -> send(a, id, "one"), () -> send(b, id, "two"));
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM messages WHERE conversation_id=?", Long.class, id))
                .isEqualTo(2);
        UUID lastSender = jdbc.queryForObject(
                "SELECT sender_id FROM messages WHERE conversation_id=? ORDER BY message_sequence DESC LIMIT 1",
                        UUID.class, id);
        UUID peer = lastSender.equals(a) ? b : a;
        assertThat(chat.getUnreadSummary(lastSender).unreadCount()).isZero();
        assertThat(chat.getUnreadSummary(peer).unreadCount()).isOne();
        var oldest = chat.listMessages(peer, id, null, 0L, 1);
        assertThat(oldest.hasMore()).isTrue();
        var newest = chat.listMessages(peer, id, null, oldest.items().get(0).sequence(), 2);
        assertThat(newest.hasMore()).isFalse();
        assertThat(chat.getUnreadSummary(peer).unreadCount()).isZero();
        assertThat(chat.listConversations(peer, 1, 2).items().get(0).peerUserId()).isEqualTo(lastSender);
        assertThat(chat.markConversationRead(peer, id).lastReadSequence()).isEqualTo(newest.items().get(0).sequence());
        assertRejected(ErrorCode.CONVERSATION_NOT_FOUND, () -> chat.listMessages(outsider, id, null, null, 1));
    }

    @Test
    void conversationSequenceIsIndependentOfMessageIds() {
        UUID id = open(a, b);
        assertThat(id.version()).isEqualTo(7);
        assertThat(chat.getConversation(b, id).lastSequence()).isZero();
        var first = chat.sendMessage(a, id,
                new SendMessageRequest(List.of(new MessagePart.Text("first"))), List.of());
        var second = chat.sendMessage(a, id,
                new SendMessageRequest(List.of(new MessagePart.Text("second"))), List.of());
        assertThat(first.id().version()).isEqualTo(7);
        assertThat(first.sequence()).isOne();
        assertThat(second.sequence()).isEqualTo(2);
        jdbc.update("UPDATE messages SET id=? WHERE id=?", uid(1), second.id());
        var detail = chat.getConversation(b, id);
        assertThat(detail.lastMessagePreview()).isEqualTo("second");
        assertThat(detail.unreadCount()).isEqualTo(2);
        assertThat(chat.listMessages(b, id, 2L, null, 1).items()).singleElement()
                .satisfies(row -> assertThat(row.id()).isEqualTo(first.id()));
        assertThat(chat.listMessages(b, id, null, 1L, 1).items()).singleElement()
                .satisfies(row -> assertThat(row.id()).isEqualTo(uid(1)));
        assertThat(chat.getConversation(b, id).lastReadSequence()).isEqualTo(2);
        assertThat(chat.getConversation(b, id).unreadCount()).isZero();
        UUID other = open(a, outsider);
        assertThat(chat.sendMessage(a, other,
                new SendMessageRequest(List.of(new MessagePart.Text("other"))), List.of()).sequence()).isOne();
    }

    @Test
    void readingConversationDetailsPreservesTheReadWatermark() {
        UUID id = open(a, b);
        send(a, id, "incoming");
        var detail = chat.getConversation(b, id);
        assertThat(detail.peerUserId()).isEqualTo(a);
        assertThat(detail.peerAvatarUrl()).isNull();
        assertThat(detail.lastReadSequence()).isZero();
        assertThat(detail.unreadCount()).isOne();
        assertThat(chat.getUnreadSummary(b).unreadCount()).isOne();
        assertRejected(ErrorCode.CONVERSATION_NOT_FOUND, () -> chat.getConversation(outsider, id));
    }

    @Test
    void readAllAdvancesConversationsWithUnreadMessages() {
        UUID id = open(a, b);
        send(a, id, "only outgoing");
        assertThat(chat.markAllConversationsRead(a).updatedCount()).isZero();
        assertThat(chat.markAllConversationsRead(b).updatedCount()).isOne();
        assertThat(chat.getUnreadSummary(b).unreadCount()).isZero();
    }

    @Test
    void sendingClearsPeerUnreadAndReadAllIncludesEarlierIncomingMessages() {
        UUID id = open(a, b);
        send(a, id, "incoming");
        assertThat(chat.getUnreadSummary(b).unreadCount()).isOne();
        send(b, id, "reply");
        assertThat(chat.getUnreadSummary(b).unreadCount()).isZero();
        assertThat(chat.markAllConversationsRead(b).updatedCount()).isZero();

        // Older conversation rows may still have a watermark preceding their own latest message.
        jdbc.update("UPDATE conversation_participants SET last_read_sequence=0 WHERE conversation_id=? AND user_id=?",
                id, b);
        assertThat(chat.getUnreadSummary(b).unreadCount()).isOne();
        assertThat(chat.markAllConversationsRead(b).updatedCount()).isOne();
        assertThat(chat.getUnreadSummary(b).unreadCount()).isZero();
    }

    @Test
    void blockPreventsWritesInEitherDirectionButPreservesHistory() {
        UUID id = open(a, b);
        send(a, id, "before block");
        blocks.blockUser(b, a);
        assertRejected(ErrorCode.CONVERSATION_BLOCKED, () -> open(a, b));
        assertRejected(ErrorCode.CONVERSATION_BLOCKED, () -> send(b, id, "blocked"));
        assertRejected(ErrorCode.CONVERSATION_BLOCKED, () -> send(a, id, "blocked"));
        assertThat(chat.listMessages(b, id, null, null, 10).items()).hasSize(1);
        blocks.unblockUser(b, a);
        send(a, id, "unblocked");
        assertThat(chat.getUnreadSummary(b).unreadCount()).isOne();
    }

    @Test
    void blockBeforeFirstChatDoesNotExposeAConversationUntilBothParticipantsAreRegistered() {
        assertThat(blocks.blockUser(a, b).blocked()).isTrue();
        UUID reserved = jdbc.queryForObject("SELECT id FROM conversations WHERE user_a_id=? AND user_b_id=?",
                UUID.class, a.compareTo(b) < 0 ? a : b, a.compareTo(b) > 0 ? a : b);
        assertThat(chat.listConversations(a, 1, 20).items()).isEmpty();
        assertThat(chat.listConversations(b, 1, 20).items()).isEmpty();
        assertRejected(ErrorCode.CONVERSATION_NOT_FOUND, () -> chat.listMessages(a, reserved, null, null, 10));
        assertRejected(ErrorCode.CONVERSATION_BLOCKED, () -> open(b, a));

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
        UUID id = open(a, b);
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
        UUID id = open(a, b);
        for (int i = 0; i < 6; i++) {
            send(b, id, "previous " + i);
        }
        var upload = png("file", "chat.png");
        var image = chat.sendMessage(a, id, new SendMessageRequest(List.of(
                new MessageInput.Upload(1), new MessagePart.Text("与"), new MessageInput.Upload(0))),
                List.of(upload, png("files", "second.png")));
        var first = (MessagePart.Image) image.content().get(0);
        var second = (MessagePart.Image) image.content().get(2);
        assertThat(first.fileId()).isNotEqualTo(second.fileId());
        assertThat(second.imageUrl()).endsWith("/messages/" + image.id() + "/images/" + second.fileId());
        cleanup.collect(second.fileId());
        assertThat(chat.getConversation(b, id).lastMessagePreview()).isEqualTo("[图片]与[图片]");
        assertThat(chat.listMessages(b, id, null, null, 1).items().get(0).content()).isEqualTo(image.content());
        for (int i = 0; i < 6; i++) {
            send(a, id, "following " + i);
        }
        assertThat(chat.readImage(b, id, image.id(), second.fileId()).toResponse().getBody().getContentAsByteArray())
                .isEqualTo(upload.getBytes());
        assertRejected(ErrorCode.CONVERSATION_NOT_FOUND,
                () -> chat.readImage(outsider, id, image.id(), first.fileId()));
        assertRejected(ErrorCode.CONVERSATION_NOT_FOUND, () -> chat.readImage(b, id, image.id(), uid(99)));
        var evidence = reports.snapshot(image.id(), b);
        assertThat(evidence.ownerId()).isEqualTo(a);
        assertThat(evidence.fileIds()).containsExactly(first.fileId(), second.fileId());
        assertThat((List<?>) evidence.content().get("messages")).hasSize(9);
        assertRejected(ErrorCode.CONVERSATION_NOT_FOUND, () -> reports.snapshot(image.id(), outsider));
    }

    @Test
    void rejectsMismatchedUploadsBeforePublishingAnyMessage() {
        UUID id = open(a, b);
        var upload = png("files", "a.png");
        var image = new MessageInput.Upload(0);
        var onlyImage = new SendMessageRequest(List.of(image));
        var duplicate = new SendMessageRequest(List.of(image, image));
        assertThatThrownBy(() -> chat.sendMessage(a, id, onlyImage, List.of()))
                .isInstanceOf(FieldValidationException.class);
        assertThatThrownBy(() -> chat.sendMessage(a, id, duplicate, List.of(upload, upload)))
                .isInstanceOf(FieldValidationException.class);
        assertThatThrownBy(() -> chat.sendMessage(a, id, onlyImage, List.of(upload, upload)))
                .isInstanceOf(FieldValidationException.class);
        var invalid = new MockMultipartFile("files", "bad.png", "image/png", new byte[]{1});
        var pair = new SendMessageRequest(List.of(image, new MessageInput.Upload(1)));
        assertRejected(ErrorCode.UNSUPPORTED_MEDIA_TYPE, () -> chat.sendMessage(a, id, pair, List.of(upload, invalid)));
        assertThat(chat.listMessages(b, id, null, null, 10).items()).isEmpty();
    }

    @Test
    void ninePhotosShareOneMessageAndCannotBeReadThroughAnotherMessage() {
        UUID id = open(a, b);
        List<MessageInput> parts = new ArrayList<>();
        List<MultipartFile> files = new ArrayList<>();
        for (int i = 0; i < 9; i++) {
            parts.add(new MessageInput.Upload(i));
            files.add(png("files", "photo" + i + ".png"));
        }
        var message = chat.sendMessage(a, id, new SendMessageRequest(parts), files);
        var rows = chat.listMessages(b, id, null, null, 10).items();
        assertThat(rows).hasSize(1);
        assertThat(rows.get(0).id()).isEqualTo(message.id());
        assertThat(rows.get(0).content()).isEqualTo(message.content());
        assertThat(reports.snapshot(message.id(), b).fileIds()).hasSize(9);
        UUID fileId = ((MessagePart.Image) message.content().get(0)).fileId();
        var other = chat.sendMessage(a, id, new SendMessageRequest(List.of(parts.get(0))), List.of(files.get(0)));
        assertRejected(ErrorCode.CONVERSATION_NOT_FOUND, () -> chat.readImage(b, id, other.id(), fileId));
    }

    private UUID open(UUID user, UUID peer) {
        return chat.createConversation(user, new CreateConversationRequest(peer, null)).id();
    }

    private void send(UUID user, UUID id, String text) {
        chat.sendMessage(user, id, new SendMessageRequest(List.of(new MessagePart.Text(text))), List.of());
    }
}
