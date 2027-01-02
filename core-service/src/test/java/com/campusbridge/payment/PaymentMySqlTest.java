package com.campusbridge.payment;

import com.campusbridge.common.error.ErrorCode;
import com.campusbridge.common.event.AccountRegistered;
import com.campusbridge.common.event.FirstVerificationApproved;
import com.campusbridge.payment.service.EscrowService;
import com.campusbridge.payment.service.PointService;
import com.campusbridge.support.MySqlTestSupport;
import com.github.f4b6a3.uuid.UuidCreator;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.UUID;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.support.TransactionTemplate;

import static com.campusbridge.support.BusinessAssertions.assertRejected;
import static com.campusbridge.support.ConcurrentActions.assertSingleWinner;
import static org.assertj.core.api.Assertions.assertThat;

class PaymentMySqlTest extends MySqlTestSupport {
    @Autowired private PointService points;
    @Autowired private EscrowService escrow;
    @Autowired private TransactionTemplate tx;

    @Test
    void insufficientFundsRollBackOrderAndDuplicateFreezeCannotDebitTwice() {
        UUID payer = user();
        UUID task = taskId();
        assertRejected(ErrorCode.INSUFFICIENT_POINTS, () -> escrow.freeze(task, payer, 101));
        assertThat(count("SELECT COUNT(*) FROM payment_orders WHERE biz_id=?", task)).isZero();
        escrow.freeze(task, payer, 20);
        assertRejected(ErrorCode.RESOURCE_CONFLICT, () -> escrow.freeze(task, payer, 20));
        assertThat(points.account(payer).balance()).isEqualTo(80);
        assertThat(points.account(payer).frozenBalance()).isEqualTo(20);
        escrow.refund(task);
        assertThat(points.account(payer).balance()).isEqualTo(100);
        assertThat(points.account(payer).frozenBalance()).isZero();
        assertThat(points.transactions(payer, null, 1, 20).items()).hasSize(3);
    }

    @Test
    void oppositeSettlementAndRefundCompeteForOneTerminalTransition() throws Exception {
        UUID payer = user();
        UUID payee = user();
        UUID task = taskId();
        escrow.freeze(task, payer, 20);
        assertSingleWinner(() -> escrow.settle(task, payee), () -> escrow.refund(task), ErrorCode.RESOURCE_CONFLICT);
        assertThat(points.account(payer).frozenBalance()).isZero();
        assertThat(points.account(payer).balance() + points.account(payee).balance()).isEqualTo(200);
        String state = jdbc.queryForObject("SELECT status FROM payment_orders WHERE biz_id=?", String.class, task);
        assertThat(state).isIn("SETTLED", "REFUNDED");
        assertThat(points.account(payee).balance()).isEqualTo("SETTLED".equals(state) ? 120 : 100);
    }

    @Test
    void dailyCheckInAndFirstVerificationAwardOnlyOnce() throws Exception {
        UUID account = user();
        assertSingleWinner(() -> points.checkIn(account), () -> points.checkIn(account),
                ErrorCode.ALREADY_CHECKED_IN_TODAY);
        assertThat(points.account(account).balance()).isEqualTo(105);
        assertThat(points.transactions(account, null, 1, 20).items()).hasSize(2);
    }

    @Test
    void checkInCalendarIncludesOnlyTheLastSevenDatesEvenWithGaps() {
        UUID id = user();
        LocalDate today = LocalDate.now(ZoneId.of("Asia/Shanghai"));
        jdbc.batchUpdate("INSERT INTO point_check_ins(user_id,check_in_date,reward_amount) VALUES(?,?,?)",
                IntStream.rangeClosed(1, 399).mapToObj(i -> new Object[]{id, today.minusDays(i), 5}).toList());

        var before = points.account(id);
        assertThat(before.checkedInToday()).isFalse();
        assertThat(before.recentCheckInDates()).hasSize(6);
        var after = points.checkIn(id);
        assertThat(after.checkedInToday()).isTrue();
        assertThat(after.recentCheckInDates()).containsExactlyElementsOf(
                IntStream.range(0, 7).mapToObj(today::minusDays).toList());
        assertThat(points.account(id)).isEqualTo(after);

        jdbc.update("DELETE FROM point_check_ins WHERE user_id=? AND check_in_date=?", id, today.minusDays(3));
        var withGap = points.account(id);
        assertThat(withGap.recentCheckInDates()).hasSize(6).contains(today.minusDays(6));
    }

    @Test
    void settlementCreditsActualPayeeAndCannotBeRepeated() {
        UUID payee = user();
        UUID payer = user();
        UUID task = taskId();
        escrow.freeze(task, payer, 27);
        escrow.settle(task, payee);
        assertRejected(ErrorCode.RESOURCE_CONFLICT, () -> escrow.settle(task, payee));
        assertThat(points.account(payee).balance()).isEqualTo(127);
        assertThat(points.account(payer).balance()).isEqualTo(73);
        assertThat(points.account(payer).frozenBalance()).isZero();
    }

    private UUID user() {
        return tx.execute(status -> {
            UUID id = insertUser();
            points.open(new AccountRegistered(id));
            points.awardVerification(new FirstVerificationApproved(id, id));
            points.awardVerification(new FirstVerificationApproved(id, id));
            return id;
        });
    }

    private UUID taskId() {
        // Escrow only needs a business ID. A task row would also be picked up by recruitment scans.
        return UuidCreator.getTimeOrderedEpoch();
    }

    private int count(String sql, UUID id) {
        return jdbc.queryForObject(sql, Integer.class, id);
    }
}
