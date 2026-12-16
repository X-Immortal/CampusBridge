package com.campusbridge.payment;

import com.campusbridge.common.error.BusinessException;
import com.campusbridge.common.event.AccountRegistered;
import com.campusbridge.common.event.FirstVerificationApproved;
import com.campusbridge.payment.service.EscrowService;
import com.campusbridge.payment.service.PointService;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.stream.IntStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.support.TransactionTemplate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@ActiveProfiles("test")
@EnabledIfEnvironmentVariable(named = "CAMPUSBRIDGE_TEST_MYSQL_URL", matches = ".+")
class PaymentMySqlTest {
    @Autowired private JdbcTemplate jdbc;
    @Autowired private PointService points;
    @Autowired private EscrowService escrow;
    @Autowired private TransactionTemplate tx;

    @DynamicPropertySource
    static void database(DynamicPropertyRegistry properties) {
        properties.add("spring.datasource.driver-class-name", () -> "com.mysql.cj.jdbc.Driver");
        properties.add("spring.datasource.url", () -> System.getenv("CAMPUSBRIDGE_TEST_MYSQL_URL"));
        properties.add("spring.datasource.username", () -> System.getenv("CAMPUSBRIDGE_TEST_MYSQL_USER"));
        properties.add("spring.datasource.password", () -> System.getenv("CAMPUSBRIDGE_TEST_MYSQL_PASSWORD"));
    }

    @BeforeEach
    void requireTestDatabase() {
        assertThat(jdbc.queryForObject("SELECT DATABASE()", String.class)).endsWith("_test");
    }

    @Test
    void insufficientFundsRollBackOrderAndDuplicateFreezeCannotDebitTwice() {
        long payer = user();
        long task = task(payer);
        assertThatThrownBy(() -> escrow.freeze(task, payer, 101)).isInstanceOf(BusinessException.class);
        assertThat(count("SELECT COUNT(*) FROM payment_orders WHERE biz_id=?", task)).isZero();
        escrow.freeze(task, payer, 20);
        assertThatThrownBy(() -> escrow.freeze(task, payer, 20)).isInstanceOf(BusinessException.class);
        assertThat(points.account(payer).balance()).isEqualTo(80);
        assertThat(points.account(payer).frozenBalance()).isEqualTo(20);
        escrow.refund(task);
        assertThat(points.account(payer).balance()).isEqualTo(100);
        assertThat(points.account(payer).frozenBalance()).isZero();
        assertThat(points.transactions(payer, null, 1, 20).items()).hasSize(3);
    }

    @Test
    void oppositeSettlementAndRefundCompeteForOneTerminalTransition() throws Exception {
        long payer = user();
        long payee = user();
        long task = task(payer);
        escrow.freeze(task, payer, 20);
        assertThat(compete(() -> escrow.settle(task, payee), () -> escrow.refund(task))).isEqualTo(1);
        assertThat(points.account(payer).frozenBalance()).isZero();
        assertThat(points.account(payer).balance() + points.account(payee).balance()).isEqualTo(200);
        String state = jdbc.queryForObject("SELECT status FROM payment_orders WHERE biz_id=?", String.class, task);
        assertThat(points.account(payee).balance()).isEqualTo("SETTLED".equals(state) ? 120 : 100);
    }

    @Test
    void dailyCheckInAndFirstVerificationAwardOnlyOnce() throws Exception {
        long account = user();
        assertThat(compete(() -> points.checkIn(account), () -> points.checkIn(account))).isEqualTo(1);
        assertThat(points.account(account).balance()).isEqualTo(105);
        assertThat(points.transactions(account, null, 1, 20).items()).hasSize(2);
    }

    @Test
    void streakContinuesFromYesterdayAcrossYearsAndStopsAtFirstGap() {
        long id = user();
        LocalDate today = LocalDate.now(ZoneId.of("Asia/Shanghai"));
        jdbc.batchUpdate("INSERT INTO point_check_ins(user_id,check_in_date,reward_amount) VALUES(?,?,?)",
                IntStream.rangeClosed(1, 399).mapToObj(i -> new Object[]{id, today.minusDays(i), 5}).toList());

        var before = points.account(id);
        assertThat(before.checkedInToday()).isFalse();
        assertThat(before.streakDays()).isEqualTo(399);
        assertThat(before.recentCheckInDates()).hasSize(6);
        var after = points.checkIn(id);
        assertThat(after.streakDays()).isEqualTo(400);
        assertThat(after.recentCheckInDates()).containsExactlyElementsOf(
                IntStream.range(0, 7).mapToObj(today::minusDays).toList());
        assertThat(points.account(id)).isEqualTo(after);

        jdbc.update("DELETE FROM point_check_ins WHERE user_id=? AND check_in_date=?", id, today.minusDays(3));
        var withGap = points.account(id);
        assertThat(withGap.streakDays()).isEqualTo(3);
        assertThat(withGap.recentCheckInDates()).hasSize(6).contains(today.minusDays(6));
    }

    @Test
    void settlementCreditsActualPayeeAndCannotBeRepeated() {
        long payee = user();
        long payer = user();
        long task = task(payer);
        escrow.freeze(task, payer, 27);
        escrow.settle(task, payee);
        assertThatThrownBy(() -> escrow.settle(task, payee)).isInstanceOf(BusinessException.class);
        assertThat(points.account(payee).balance()).isEqualTo(127);
        assertThat(points.account(payer).balance()).isEqualTo(73);
        assertThat(points.account(payer).frozenBalance()).isZero();
    }

    private int compete(Runnable first, Runnable second) throws Exception {
        var pool = Executors.newFixedThreadPool(2);
        var start = new CountDownLatch(1);
        try {
            var a = pool.submit(() -> attempt(start, first));
            var b = pool.submit(() -> attempt(start, second));
            start.countDown();
            return a.get(10, TimeUnit.SECONDS) + b.get(10, TimeUnit.SECONDS);
        } finally {
            pool.shutdownNow();
        }
    }

    private int attempt(CountDownLatch start, Runnable action) throws InterruptedException {
        start.await();
        try {
            action.run();
            return 1;
        } catch (BusinessException conflict) {
            assertThat(conflict.getErrorCode().getHttpStatus().value()).isEqualTo(409);
            return 0;
        }
    }

    private long user() {
        return tx.execute(status -> {
            String email = UUID.randomUUID() + "@example.test";
            jdbc.update("INSERT INTO users(email,password_hash) VALUES(?,'unused')", email);
            long id = jdbc.queryForObject("SELECT id FROM users WHERE email=?", Long.class, email);
            points.open(new AccountRegistered(id));
            points.awardVerification(new FirstVerificationApproved(id, id));
            points.awardVerification(new FirstVerificationApproved(id, id));
            return id;
        });
    }

    private long task(long payer) {
        return tx.execute(status -> {
            jdbc.update("""
                INSERT INTO tasks(category,matching_mode,description,campus,location,deadline,
                    delivery_deadline,reward_type,
                    completion_standard,title,requester_id)
                VALUES ('ERRAND','DIRECT_ACCEPT','Fixture','Campus','Gate',NOW(),
                    NOW()+INTERVAL 1 DAY,'FREE','Deliver','Fixture',?)
                """, payer);
            return jdbc.queryForObject("SELECT LAST_INSERT_ID()", Long.class);
        });
    }

    private int count(String sql, long id) {
        return jdbc.queryForObject(sql, Integer.class, id);
    }
}
