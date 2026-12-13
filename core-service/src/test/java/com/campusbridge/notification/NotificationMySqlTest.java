package com.campusbridge.notification;

import com.campusbridge.account.enums.UserRole;
import com.campusbridge.account.security.JwtTokenIssuer;
import com.campusbridge.common.enums.NotificationType;
import com.campusbridge.common.error.BusinessException;
import com.campusbridge.common.event.NotificationRequested;
import com.campusbridge.common.spi.RelatedType;
import com.campusbridge.notification.dto.query.NotificationQuery;
import com.campusbridge.notification.mapper.NotificationMapper;
import com.campusbridge.notification.service.NotificationService;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.support.TransactionTemplate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.awaitility.Awaitility.await;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@EnabledIfEnvironmentVariable(named = "CAMPUSBRIDGE_TEST_MYSQL_URL", matches = ".+")
class NotificationMySqlTest {
    @Autowired private ApplicationEventPublisher events;
    @Autowired private TransactionTemplate transactions;
    @Autowired private NotificationService notifications;
    @Autowired private NotificationMapper mapper;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private MockMvc mvc;
    @Autowired private JwtTokenIssuer tokens;
    private long receiver;
    private long other;

    @DynamicPropertySource
    static void mysql(DynamicPropertyRegistry properties) {
        properties.add("spring.datasource.driver-class-name", () -> "com.mysql.cj.jdbc.Driver");
        properties.add("spring.datasource.url", () -> System.getenv("CAMPUSBRIDGE_TEST_MYSQL_URL"));
        properties.add("spring.datasource.username", () -> System.getenv("CAMPUSBRIDGE_TEST_MYSQL_USER"));
        properties.add("spring.datasource.password", () -> System.getenv("CAMPUSBRIDGE_TEST_MYSQL_PASSWORD"));
    }

    @BeforeEach
    void createUsers() {
        assertThat(jdbc.queryForObject("SELECT DATABASE()", String.class)).endsWith("_test");
        receiver = user();
        other = user();
    }

    private long user() {
        String email = UUID.randomUUID() + "@example.test";
        jdbc.update("INSERT INTO users(email,password_hash) VALUES(?,?)", email, "unused");
        return jdbc.queryForObject("SELECT id FROM users WHERE email=?", Long.class, email);
    }

    @AfterEach
    void clean() {
        jdbc.update("DELETE FROM notifications WHERE receiver_id IN (?,?)", receiver, other);
        jdbc.update("DELETE FROM users WHERE id IN (?,?)", receiver, other);
    }

    @Test
    void rollbackDropsRequestsAndCommittedBatchBecomesVisibleOutsideThePublisherTransaction() {
        transactions.executeWithoutResult(tx -> {
            events.publishEvent(request(receiver, 999));
            tx.setRollbackOnly();
        });
        transactions.executeWithoutResult(tx -> {
            for (int i = 1; i <= 25; i++) {
                events.publishEvent(request(receiver, i));
            }
            events.publishEvent(request(other, 1));
            assertThat(notifications.countUnread(receiver).unreadCount()).isZero();
        });
        await().atMost(Duration.ofSeconds(10)).untilAsserted(() -> {
            assertThat(notifications.countUnread(receiver).unreadCount()).isEqualTo(25);
            assertThat(notifications.countUnread(other).unreadCount()).isOne();
        });
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM notifications WHERE receiver_id=? AND related_id=999",
                Integer.class, receiver)).isZero();

        NotificationQuery query = new NotificationQuery();
        query.setKeyword("任务完成");
        query.setTypes(Set.of(NotificationType.FULFILLMENT_COMPLETED));
        query.setUnreadOnly(true);
        query.setSize(3);
        var page = notifications.list(receiver, query);
        assertThat(page.total()).isEqualTo(25);
        assertThat(notifications.countUnread(receiver).task()).isEqualTo(25);
        assertThat(notifications.countUnread(receiver).social()).isZero();
        assertThat(page.items()).hasSize(3);
        long id = page.items().get(0).id();
        assertThatThrownBy(() -> notifications.markRead(other, id)).isInstanceOf(BusinessException.class);
        var read = notifications.markRead(receiver, id);
        assertThat(notifications.markRead(receiver, id)).isEqualTo(read);
        assertThat(notifications.countUnread(receiver).unreadCount()).isEqualTo(24);
        var expected = jdbc.queryForList("SELECT id FROM notifications WHERE receiver_id=? AND read_at IS NULL",
                Long.class, receiver);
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
        String insert = "INSERT INTO notifications(receiver_id,type,title,content,related_type) "
                + "VALUES(?,'FULFILLMENT_COMPLETED','任务完成','已结算','FULFILLMENT')";
        jdbc.update(insert, receiver);
        transactions.executeWithoutResult(tx -> {
            var ids = mapper.lockUnreadIds(receiver);
            assertThat(ids).hasSize(1);
            CompletableFuture.runAsync(() -> jdbc.update(insert, receiver)).orTimeout(5, TimeUnit.SECONDS).join();
            assertThat(mapper.markBatchRead(receiver, ids, LocalDateTime.now())).isOne();
        });
        assertThat(notifications.countUnread(receiver).unreadCount()).isOne();
        long latest = jdbc.queryForObject("SELECT MAX(id) FROM notifications WHERE receiver_id=?",
                Long.class, receiver);
        mvc.perform(post("/notifications/read-all").header("Authorization", bearer(receiver)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.updatedCount").value(1))
                .andExpect(jsonPath("$.data.updatedIds.length()").value(1))
                .andExpect(jsonPath("$.data.updatedIds[0]").value(latest));
        assertThat(notifications.countUnread(receiver).unreadCount()).isZero();
    }

    @Test
    void onlyTheReceiverCanReadOrDeleteANotification() throws Exception {
        transactions.executeWithoutResult(tx -> events.publishEvent(request(receiver, 31)));
        await().atMost(Duration.ofSeconds(10)).untilAsserted(
                () -> assertThat(notifications.countUnread(receiver).unreadCount()).isOne());
        long id = notifications.list(receiver, new NotificationQuery()).items().get(0).id();
        String path = "/notifications/" + id;
        mvc.perform(get(path)).andExpect(status().isUnauthorized());
        mvc.perform(delete(path)).andExpect(status().isUnauthorized());
        mvc.perform(get(path).header("Authorization", bearer(other))).andExpect(status().isNotFound());
        mvc.perform(delete(path).header("Authorization", bearer(other))).andExpect(status().isNotFound());
        mvc.perform(get(path).header("Authorization", bearer(receiver)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.id").value(id))
                .andExpect(jsonPath("$.data.relatedType").value("FULFILLMENT"))
                .andExpect(jsonPath("$.data.relatedId").value(31));
        assertThat(notifications.countUnread(receiver).unreadCount()).isOne();
        mvc.perform(delete(path).header("Authorization", bearer(receiver))).andExpect(status().isNoContent());
        mvc.perform(get(path).header("Authorization", bearer(receiver))).andExpect(status().isNotFound());
        mvc.perform(delete(path).header("Authorization", bearer(receiver))).andExpect(status().isNotFound());
        assertThat(notifications.countUnread(receiver).unreadCount()).isZero();
        assertThat(notifications.list(receiver, new NotificationQuery()).total()).isZero();
    }

    private String bearer(long userId) {
        return "Bearer " + tokens.issueAccessToken(userId, UserRole.USER, false, UUID.randomUUID().toString());
    }

    private NotificationRequested request(long receiverId, long fulfillmentId) {
        return new NotificationRequested(receiverId, NotificationType.FULFILLMENT_COMPLETED, "任务完成", "已结算",
                RelatedType.FULFILLMENT, fulfillmentId);
    }
}
