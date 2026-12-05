package com.campusbridge.core.notification;

import com.campusbridge.core.common.enums.NotificationType;
import com.campusbridge.core.common.BusinessException;
import com.campusbridge.core.common.event.NotificationRequested;
import com.campusbridge.core.common.spi.RelatedType;
import com.campusbridge.core.notification.dto.query.NotificationQuery;
import com.campusbridge.core.notification.service.NotificationService;
import java.time.Duration;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.support.TransactionTemplate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.awaitility.Awaitility.await;

@SpringBootTest
@ActiveProfiles("test")
@EnabledIfEnvironmentVariable(named = "CAMPUSBRIDGE_TEST_MYSQL_URL", matches = ".+")
class NotificationMySqlTest {
    @Autowired private ApplicationEventPublisher events;
    @Autowired private TransactionTemplate transactions;
    @Autowired private NotificationService notifications;
    @Autowired private JdbcTemplate jdbc;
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
            assertThat(notifications.countUnread(receiver)).isZero();
        });
        await().atMost(Duration.ofSeconds(10)).untilAsserted(() -> {
            assertThat(notifications.countUnread(receiver)).isEqualTo(25);
            assertThat(notifications.countUnread(other)).isOne();
        });
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM notifications WHERE receiver_id=? AND related_id=999",
                Integer.class, receiver)).isZero();

        NotificationQuery query = new NotificationQuery();
        query.setKeyword("任务完成");
        query.setTypes(Set.of(NotificationType.FULFILLMENT_COMPLETED));
        query.setUnreadOnly(true);
        query.setSize(3);
        var page = notifications.list(receiver, query);
        assertThat(page.getTotal()).isEqualTo(25);
        assertThat(page.getItems()).hasSize(3);
        long id = page.getItems().get(0).id();
        assertThatThrownBy(() -> notifications.markRead(other, id)).isInstanceOf(BusinessException.class);
        var read = notifications.markRead(receiver, id);
        assertThat(notifications.markRead(receiver, id)).isEqualTo(read);
        assertThat(notifications.countUnread(receiver)).isEqualTo(24);
        assertThat(notifications.markAllRead(receiver).updatedCount()).isEqualTo(24);
        assertThat(notifications.markAllRead(receiver).updatedCount()).isZero();
        assertThat(notifications.list(receiver, query).getTotal()).isZero();
        assertThat(notifications.countUnread(other)).isOne();
    }

    private NotificationRequested request(long receiverId, long fulfillmentId) {
        return new NotificationRequested(receiverId, NotificationType.FULFILLMENT_COMPLETED, "任务完成", "已结算",
                RelatedType.FULFILLMENT, fulfillmentId);
    }
}
