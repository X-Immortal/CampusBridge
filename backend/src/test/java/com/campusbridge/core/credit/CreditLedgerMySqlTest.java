package com.campusbridge.core.credit;

import com.campusbridge.core.common.event.AccountRegistered;
import com.campusbridge.core.common.event.FirstVerificationApproved;
import com.campusbridge.core.credit.enums.CreditEvent;
import com.campusbridge.core.credit.enums.CreditLevel;
import com.campusbridge.core.credit.service.CreditLedger;
import com.campusbridge.core.credit.mapper.CreditLedgerMapper;
import com.campusbridge.core.credit.mapper.UserCreditMapper;
import java.time.LocalDate;
import java.util.List;
import java.util.concurrent.CyclicBarrier;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("test")
@EnabledIfEnvironmentVariable(named = "CAMPUSBRIDGE_TEST_MYSQL_URL", matches = ".+")
class CreditLedgerMySqlTest {
    @Autowired private CreditLedger ledger;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private PlatformTransactionManager manager;
    @Autowired private CreditLedgerMapper mapper;
    @Autowired private UserCreditMapper credits;
    private long first;
    private long second;

    @DynamicPropertySource
    static void mysql(DynamicPropertyRegistry properties) {
        properties.add("spring.datasource.driver-class-name", () -> "com.mysql.cj.jdbc.Driver");
        properties.add("spring.datasource.url", () -> System.getenv("CAMPUSBRIDGE_TEST_MYSQL_URL"));
        properties.add("spring.datasource.username", () -> System.getenv("CAMPUSBRIDGE_TEST_MYSQL_USER"));
        properties.add("spring.datasource.password", () -> System.getenv("CAMPUSBRIDGE_TEST_MYSQL_PASSWORD"));
    }

    @BeforeEach
    void openProfiles() {
        assertThat(jdbc.queryForObject("SELECT DATABASE()", String.class)).endsWith("_test");
        first = open();
        second = open();
    }

    private long open() {
        String email = "credit-" + UUID.randomUUID() + "@example.test";
        jdbc.update("INSERT INTO users(email,password_hash) VALUES(?,?)", email, "unused");
        long id = jdbc.queryForObject("SELECT id FROM users WHERE email=?", Long.class, email);
        ledger.registered(new AccountRegistered(id));
        return id;
    }

    @AfterEach
    void clean() {
        jdbc.update("DELETE FROM credit_records WHERE user_id IN (?,?)", first, second);
        jdbc.update("DELETE FROM user_credits WHERE user_id IN (?,?)", first, second);
        jdbc.update("DELETE FROM users WHERE id IN (?,?)", first, second);
    }

    @Test
    void concurrentCompletionsAndReviewsRespectTwoIndependentDailyLimits() throws Exception {
        var executor = Executors.newFixedThreadPool(2);
        try {
            var start = new CountDownLatch(1);
            var left = executor.submit(() -> {
                start.await();
                ledger.complete(first, second, 100, true);
                return null;
            });
            var right = executor.submit(() -> {
                start.await();
                ledger.complete(first, second, 101, true);
                return null;
            });
            start.countDown();
            left.get(8, TimeUnit.SECONDS);
            right.get(8, TimeUnit.SECONDS);
            assertThat(ledger.apply(second, first, CreditEvent.REVIEW_POSITIVE_5, 11)).isEqualTo(3);
            assertThat(ledger.apply(first, second, CreditEvent.REVIEW_POSITIVE_4, 11)).isOne();
            assertThat(ledger.apply(second, first, CreditEvent.REVIEW_POSITIVE_4, 12)).isZero();
            assertThat(ledger.apply(first, second, CreditEvent.REVIEW_POSITIVE_5, 12)).isZero();
            ledger.complete(second, first, 102, true);
            assertThat(ledger.profile(second).score()).isEqualTo(77);
            assertThat(ledger.profile(first).score()).isEqualTo(73);
            assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM credit_records WHERE user_id IN (?,?)",
                    Long.class, first, second)).isEqualTo(4);
        } finally {
            executor.shutdownNow();
        }
    }

    @Test
    void concurrentFirstAwardsForUnrelatedPairsCanInsertIntoAnEmptyIndexRange() throws Exception {
        long third = open();
        long fourth = open();
        var executor = Executors.newFixedThreadPool(2);
        var barrier = new CyclicBarrier(2);
        try {
            var left = executor.submit(() -> firstAward(first, second, barrier));
            var right = executor.submit(() -> firstAward(third, fourth, barrier));
            left.get(15, TimeUnit.SECONDS);
            right.get(15, TimeUnit.SECONDS);
            assertThat(ledger.profile(second).score()).isEqualTo(74);
            assertThat(ledger.profile(fourth).score()).isEqualTo(74);
        } finally {
            executor.shutdownNow();
            jdbc.update("DELETE FROM credit_records WHERE user_id IN (?,?)", third, fourth);
            jdbc.update("DELETE FROM user_credits WHERE user_id IN (?,?)", third, fourth);
            jdbc.update("DELETE FROM users WHERE id IN (?,?)", third, fourth);
        }
    }

    private void firstAward(long requester, long provider, CyclicBarrier barrier) {
        var tx = new TransactionTemplate(manager);
        tx.setIsolationLevel(TransactionDefinition.ISOLATION_READ_COMMITTED);
        tx.executeWithoutResult(status -> {
            var day = LocalDate.now(java.time.ZoneId.of("Asia/Shanghai")).atStartOfDay();
            credits.lock(requester);
            credits.lock(provider);
            mapper.dailyCompletion(requester, provider, List.of(CreditEvent.FULFILLMENT_COMPLETED_PROVIDER),
                    day, day.plusDays(1));
            try {
                barrier.await(5, TimeUnit.SECONDS);
            } catch (Exception ex) {
                throw new IllegalStateException(ex);
            }
            ledger.complete(requester, provider, 1000 + requester, true);
        });
    }

    @Test
    void firstVerificationIsOnceAndNegativeEntriesClampAtZeroWithActualDelta() {
        ledger.verified(new FirstVerificationApproved(first, 9));
        ledger.verified(new FirstVerificationApproved(first, 10));
        assertThat(ledger.profile(first).score()).isEqualTo(75);
        ledger.apply(first, null, CreditEvent.REPORT_SEVERE, 20);
        ledger.apply(first, null, CreditEvent.REPORT_SEVERE, 21);
        ledger.apply(first, null, CreditEvent.REPORT_MINOR, 22);
        assertThat(ledger.profile(first).level()).isEqualTo(CreditLevel.POOR);
        assertThat(ledger.profile(first).score()).isZero();
        assertThat(jdbc.queryForObject("SELECT change_value FROM credit_records WHERE user_id=? AND source_id=22",
                Integer.class, first)).isEqualTo(-5);
    }
}
