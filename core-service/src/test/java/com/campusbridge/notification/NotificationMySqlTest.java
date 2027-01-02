package com.campusbridge.notification;

import com.campusbridge.account.enums.UserRole;
import com.campusbridge.account.security.JwtTokenIssuer;
import com.campusbridge.common.enums.NotificationType;
import com.campusbridge.common.error.ErrorCode;
import com.campusbridge.common.event.NotificationRequested;
import com.campusbridge.common.spi.RelatedType;
import com.campusbridge.notification.dto.query.NotificationQuery;
import com.campusbridge.notification.mapper.NotificationMapper;
import com.campusbridge.notification.service.NotificationService;
import com.campusbridge.support.MySqlTestSupport;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.support.TransactionTemplate;

import static com.campusbridge.support.BusinessAssertions.assertRejected;
import static com.campusbridge.support.TestIds.newId;
import static com.campusbridge.support.TestIds.uid;
import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@AutoConfigureMockMvc
class NotificationMySqlTest extends MySqlTestSupport {
    @Autowired private ApplicationEventPublisher events;
    @Autowired private TransactionTemplate transactions;
    @Autowired private NotificationService notifications;
    @Autowired private NotificationMapper mapper;
    @Autowired private MockMvc mvc;
    @Autowired private JwtTokenIssuer tokens;
    private UUID receiver;
    private UUID other;

    @BeforeEach
    void createUsers() {
        receiver = insertUser();
        other = insertUser();
    }

    @AfterEach
    void clean() {
        jdbc.update("DELETE FROM notifications WHERE receiver_id IN (?,?)", receiver, other);
        jdbc.update("DELETE FROM users WHERE id IN (?,?)", receiver, other);
    }

    @Test
    void rollbackDropsRequestsAndCommittedBatchBecomesVisibleOutsideThePublisherTransaction() {
        transactions.executeWithoutResult(tx -> {
            events.publishEvent(request(receiver, uid(999)));
            tx.setRollbackOnly();
        });
        transactions.executeWithoutResult(tx -> {
            for (int i = 1; i <= 25; i++) {
                events.publishEvent(request(receiver, uid(i)));
            }
            events.publishEvent(request(other, uid(1)));
            assertThat(notifications.countUnread(receiver).unreadCount()).isZero();
        });
        await().atMost(Duration.ofSeconds(10)).untilAsserted(() -> {
            assertThat(notifications.countUnread(receiver).unreadCount()).isEqualTo(25);
            assertThat(notifications.countUnread(other).unreadCount()).isOne();
        });
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM notifications WHERE receiver_id=? AND related_id=?",
                Integer.class, receiver, uid(999))).isZero();

        NotificationQuery query = new NotificationQuery();
        query.setKeyword("任务完成");
        query.setTypes(Set.of(NotificationType.COMPLETION_CONFIRMED));
        query.setUnreadOnly(true);
        query.setSize(3);
        var page = notifications.list(receiver, query);
        assertThat(page.total()).isEqualTo(25);
        assertThat(notifications.countUnread(receiver).task()).isEqualTo(25);
        assertThat(notifications.countUnread(receiver).social()).isZero();
        assertThat(page.items()).hasSize(3);
        UUID id = page.items().get(0).id();
        assertRejected(ErrorCode.NOTIFICATION_NOT_FOUND, () -> notifications.markRead(other, id));
        var read = notifications.markRead(receiver, id);
        assertThat(notifications.markRead(receiver, id)).isEqualTo(read);
        assertThat(notifications.countUnread(receiver).unreadCount()).isEqualTo(24);
        var expected = jdbc.queryForList("SELECT id FROM notifications WHERE receiver_id=? AND read_at IS NULL",
                UUID.class, receiver);
        var batch = notifications.markAllRead(receiver);
        assertThat(batch.updatedCount()).isEqualTo(24);
        assertThat(batch.updatedIds()).containsExactlyInAnyOrderElementsOf(expected);
        var repeated = notifications.markAllRead(receiver);
        assertThat(repeated.updatedCount()).isZero();
        assertThat(repeated.updatedIds()).isEmpty();
        assertThat(notifications.list(receiver, query).total()).isZero();
        assertThat(notifications.countUnread(other).unreadCount()).isOne();
    }

    @Test
    void notificationArrivingAfterTheBatchWasLockedStaysUnreadUntilTheNextVisit() throws Exception {
        String insert = "INSERT INTO notifications(id,receiver_id,type,title,content,related_type) "
                + "VALUES(?,?,'COMPLETION_CONFIRMED','任务完成','已结算','TASK')";
        jdbc.update(insert, newId(), receiver);
        transactions.executeWithoutResult(tx -> {
            var ids = mapper.lockUnreadIds(receiver);
            assertThat(ids).hasSize(1);
            CompletableFuture.runAsync(() -> jdbc.update(insert, newId(), receiver))
                    .orTimeout(5, TimeUnit.SECONDS).join();
            assertThat(mapper.markBatchRead(receiver, ids, LocalDateTime.now())).isOne();
        });
        assertThat(notifications.countUnread(receiver).unreadCount()).isOne();
        UUID latest = jdbc.queryForObject("SELECT MAX(id) FROM notifications WHERE receiver_id=?",
                UUID.class, receiver);
        mvc.perform(post("/notifications/read-all").header("Authorization", bearer(receiver)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.updatedCount").value(1))
                .andExpect(jsonPath("$.data.updatedIds.length()").value(1))
                .andExpect(jsonPath("$.data.updatedIds[0]").value(latest.toString()));
        assertThat(notifications.countUnread(receiver).unreadCount()).isZero();
    }

    @Test
    void onlyTheReceiverCanReadOrDeleteANotification() throws Exception {
        transactions.executeWithoutResult(tx -> events.publishEvent(request(receiver, uid(31))));
        await().atMost(Duration.ofSeconds(10)).untilAsserted(
                () -> assertThat(notifications.countUnread(receiver).unreadCount()).isOne());
        UUID id = notifications.list(receiver, new NotificationQuery()).items().get(0).id();
        String path = "/notifications/" + id;
        mvc.perform(get(path)).andExpect(status().isUnauthorized());
        mvc.perform(delete(path)).andExpect(status().isUnauthorized());
        mvc.perform(get(path).header("Authorization", bearer(other))).andExpect(status().isNotFound());
        mvc.perform(delete(path).header("Authorization", bearer(other))).andExpect(status().isNotFound());
        mvc.perform(get(path).header("Authorization", bearer(receiver)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.id").value(id.toString()))
                .andExpect(jsonPath("$.data.relatedType").value("TASK"))
                .andExpect(jsonPath("$.data.relatedId").value(uid(31).toString()));
        assertThat(notifications.countUnread(receiver).unreadCount()).isOne();
        mvc.perform(delete(path).header("Authorization", bearer(receiver))).andExpect(status().isNoContent());
        mvc.perform(get(path).header("Authorization", bearer(receiver))).andExpect(status().isNotFound());
        mvc.perform(delete(path).header("Authorization", bearer(receiver))).andExpect(status().isNotFound());
        assertThat(notifications.countUnread(receiver).unreadCount()).isZero();
        assertThat(notifications.list(receiver, new NotificationQuery()).total()).isZero();
    }

    private String bearer(UUID userId) {
        return "Bearer " + tokens.issueAccessToken(userId, UserRole.USER, false, UUID.randomUUID().toString());
    }

    private NotificationRequested request(UUID receiverId, UUID taskId) {
        return new NotificationRequested(receiverId, NotificationType.COMPLETION_CONFIRMED, "任务完成", "已结算",
                RelatedType.TASK, taskId);
    }
}
