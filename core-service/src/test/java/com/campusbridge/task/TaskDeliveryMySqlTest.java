package com.campusbridge.task;

import com.campusbridge.common.error.BusinessException;
import com.campusbridge.common.error.ErrorCode;
import com.campusbridge.common.page.PageQuery;
import com.campusbridge.task.dto.request.HandleNegotiationRequest;
import com.campusbridge.task.dto.request.ProposeNegotiationRequest;
import com.campusbridge.task.dto.request.SubmitCompletionRequest;
import com.campusbridge.task.enums.NegotiationAction;
import com.campusbridge.task.enums.NegotiationExpiry;
import com.campusbridge.task.enums.NegotiationStatus;
import com.campusbridge.task.enums.TaskNextAction;
import com.campusbridge.task.service.CompletionService;
import com.campusbridge.task.service.DisputeService;
import com.campusbridge.task.service.NegotiationService;
import com.campusbridge.task.service.TaskReadService;
import com.campusbridge.task.service.TaskTimeoutService;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;

import static com.campusbridge.support.BusinessAssertions.assertRejected;
import static com.campusbridge.support.ConcurrentActions.assertSingleWinner;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.awaitility.Awaitility.await;

class TaskDeliveryMySqlTest extends TaskMySqlSupport {
    @Autowired private CompletionService completion;
    @Autowired private NegotiationService negotiations;
    @Autowired private DisputeService disputes;
    @Autowired private TaskReadService records;
    @Autowired private TaskTimeoutService timeouts;

    @Test
    void paymentFailureRollsBackConfirmationAndHistory() {
        UUID id = startTask();
        UUID proof = completion.submitCompletionProof(provider, id, new SubmitCompletionRequest("已送到")).getId();
        jdbc.update("UPDATE point_accounts SET frozen_balance=0 WHERE user_id=?", owner);
        assertRejected(ErrorCode.INSUFFICIENT_POINTS, () -> completion.confirmCompletion(owner, id, proof));
        assertThat(state(id)).isEqualTo("PENDING_CONFIRMATION");
        assertThat(order(id)).isEqualTo("FROZEN");
        assertThat(eventCount(id, "COMPLETION_CONFIRMED")).isZero();
        jdbc.update("UPDATE point_accounts SET frozen_balance=12 WHERE user_id=?", owner);
        completion.confirmCompletion(owner, id, proof);
        assertThat(order(id)).isEqualTo("SETTLED");
    }

    @Test
    void resubmissionRestartsConfirmationAndDelayedRemindersDoNotMoveIt() {
        UUID id = startTask();
        var request = new SubmitCompletionRequest("交付");
        UUID first = completion.submitCompletionProof(provider, id, request).getId();
        completion.rejectCompletion(owner, id, first, "补充说明");
        assertThat(tasks.pending(provider, new PageQuery()).items().get(0).nextAction())
                .isEqualTo(TaskNextAction.RESUBMIT);
        UUID second = completion.submitCompletionProof(provider, id, request).getId();
        assertRejected(ErrorCode.TASK_STATE_CONFLICT, () -> completion.confirmCompletion(owner, id, first));
        assertRejected(ErrorCode.TASK_STATE_CONFLICT, () -> completion.rejectCompletion(owner, id, first, "旧凭证"));
        jdbc.update("UPDATE completion_proofs SET submitted_at=NOW()-INTERVAL 30 HOUR WHERE id=?", second);
        timeouts.processTimeouts(LocalDateTime.now());
        assertThat(tasks.pending(owner, new PageQuery()).items().get(0).nextAction()).isEqualTo(TaskNextAction.CONFIRM);
        assertThat(text("SELECT confirmation_reminded_at FROM completion_proofs WHERE id=?", second)).isNotNull();
        jdbc.update("UPDATE completion_proofs SET submitted_at=NOW()-INTERVAL 48 HOUR WHERE id=?", second);
        assertThat(tasks.pendingCount(owner)).isZero();
        assertRejected(ErrorCode.TASK_STATE_CONFLICT, () -> completion.confirmCompletion(owner, id, second));
        assertRejected(ErrorCode.TASK_STATE_CONFLICT, () -> completion.rejectCompletion(owner, id, second, "超时"));
        assertRejected(ErrorCode.TASK_STATE_CONFLICT, () -> disputes.open(owner, id, "超时", List.of()));
        timeouts.processTimeouts(LocalDateTime.now());
        timeouts.processTimeouts(LocalDateTime.now());
        assertThat(order(id)).isEqualTo("SETTLED");
        assertThat(eventCount(id, "CONFIRMATION_TIMEOUT_COMPLETED")).isOne();
    }

    @Test
    void requesterCanExtendDuringGracePeriodWithoutEndingNegotiation() {
        var task = tasks.createTask(asVerified(owner), form());
        UUID id = task.id();
        matching.acceptDirect(asVerified(provider), id, 1);
        var next = task.createdAt().plusDays(30);
        assertRejected(ErrorCode.ACCESS_DENIED, () -> tasks.extend(provider, id, next));
        assertRejected(ErrorCode.INVALID_REQUEST, () -> tasks.extend(owner, id, next.plusSeconds(1)));
        assertRejected(ErrorCode.INVALID_REQUEST, () -> tasks.extend(owner, id, task.deliveryDeadline()));
        negotiations.propose(provider, id, new ProposeNegotiationRequest("无法继续"));
        jdbc.update("UPDATE tasks SET delivery_deadline=NOW()-INTERVAL 23 HOUR WHERE id=?", id);
        tasks.extend(owner, id, next);
        assertThat(tasks.pendingCount(owner)).isOne();
        assertThat(tasks.getTaskDetail(id, owner).deliveryDeadline()).isEqualTo(next);
        assertThat(eventCount(id, "EXTENDED")).isOne();
    }

    @Test
    void expiredRequestsLeaveTheOverviewImmediatelyAndCannotBlockNewRequests() {
        UUID id = startTask();
        var release = new ProposeNegotiationRequest("没有时间");
        var first = negotiations.propose(provider, id, release);
        assertThat(tasks.pendingCount(owner)).isOne();
        jdbc.update("UPDATE task_negotiations SET expires_at=NOW() WHERE id=?", first.id());
        assertThat(tasks.pendingCount(owner)).isZero();
        var accept = new HandleNegotiationRequest(NegotiationAction.ACCEPT, null);
        assertRejected(ErrorCode.TASK_STATE_CONFLICT, () -> negotiations.handle(owner, id, first.id(), accept));
        assertThat(records.readRecord(id, owner).negotiations().get(0).status())
                .isEqualTo(NegotiationStatus.EXPIRED);
        var second = negotiations.propose(provider, id, release);
        var reject = new HandleNegotiationRequest(NegotiationAction.REJECT, " 已交接 ");
        assertThat(negotiations.handle(owner, id, second.id(), reject).rejectionReason()).isEqualTo("已交接");
        var third = negotiations.propose(owner, id, release);
        negotiations.handle(owner, id, third.id(), new HandleNegotiationRequest(NegotiationAction.WITHDRAW, null));
        assertThat(eventCount(id, "NEGOTIATION_EXPIRED")).isOne();
        assertThat(state(id)).isEqualTo("IN_PROGRESS");
    }

    @Test
    void submissionInvalidatesNegotiationAndOnlyTwoReturnsAreAllowed() {
        UUID id = startTask();
        var release = new ProposeNegotiationRequest("临时有事");
        negotiations.propose(provider, id, release);
        jdbc.update("UPDATE tasks SET delivery_deadline=NOW()-INTERVAL 1 HOUR WHERE id=?", id);
        var proof = new SubmitCompletionRequest("已提交");
        var first = completion.submitCompletionProof(provider, id, proof);
        assertThat(first.getDeliveryDeadline()).isBefore(first.getSubmittedAt());
        assertRejected(ErrorCode.TASK_STATE_CONFLICT, () -> completion.submitCompletionProof(provider, id, proof));
        assertRejected(ErrorCode.TASK_STATE_CONFLICT, () -> negotiations.propose(provider, id, release));
        var pending = records.readRecord(id, owner);
        assertThat(pending.submissions()).hasSize(1);
        assertThat(pending.autoConfirmAt()).isEqualTo(first.getSubmittedAt().plusHours(48));
        completion.rejectCompletion(owner, id, first.getId(), "请补图");
        var detail = records.readRecord(id, provider);
        assertThat(detail.negotiations().get(0).expiryReason()).isEqualTo(NegotiationExpiry.SUBMITTED);
        assertThat(tasks.getTaskDetail(id, provider).deliveryDeadline())
                .isEqualTo(detail.submissions().get(0).proof().rejectedAt().plusHours(24));
        UUID second = completion.submitCompletionProof(provider, id, proof).getId();
        completion.rejectCompletion(owner, id, second, "请补说明");
        UUID third = completion.submitCompletionProof(provider, id, proof).getId();
        assertRejected(ErrorCode.TASK_STATE_CONFLICT, () -> completion.rejectCompletion(owner, id, third, "再补充"));
        completion.confirmCompletion(owner, id, third);
        assertThat(order(id)).isEqualTo("SETTLED");
    }

    @Test
    void concurrentProposalsAndReleaseVersusSubmissionHaveOnlyOneWinner() throws Exception {
        UUID id = startTask();
        var release = new ProposeNegotiationRequest("无法交接");
        assertSingleWinner(() -> negotiations.propose(owner, id, release),
                () -> negotiations.propose(provider, id, release),
                ErrorCode.TASK_STATE_CONFLICT);
        var pending = records.readRecord(id, owner).negotiations().get(0);
        UUID responder = pending.initiatorId().equals(owner) ? provider : owner;
        var agree = new HandleNegotiationRequest(NegotiationAction.ACCEPT, null);
        assertSingleWinner(() -> negotiations.handle(responder, id, pending.id(), agree),
                () -> completion.submitCompletionProof(provider, id, new SubmitCompletionRequest("完成")),
                ErrorCode.TASK_STATE_CONFLICT);
        var detail = records.readRecord(id, provider);
        var result = detail.negotiations().get(0).status();
        assertThat(result).isEqualTo(detail.submissions().isEmpty()
                ? NegotiationStatus.ACCEPTED : NegotiationStatus.EXPIRED);
        assertThat(order(id)).isEqualTo(detail.submissions().isEmpty() ? "REFUNDED" : "FROZEN");
    }

    @Test
    void deliveryRemindersAreOncePerRoundAndTimeoutRefundsOnce() {
        UUID id = tasks.createTask(asVerified(owner), form()).id();
        var now = LocalDateTime.now().withNano(0);
        jdbc.update("UPDATE tasks SET deadline=?,delivery_deadline=? WHERE id=?",
                now.plusMinutes(10), now.plusMinutes(20), id);
        matching.acceptDirect(asVerified(provider), id, 1);
        timeouts.processTimeouts(now);
        jdbc.update("UPDATE tasks SET delivery_deadline=? WHERE id=?", now.minusSeconds(1), id);
        timeouts.processTimeouts(now);
        timeouts.processTimeouts(now);
        jdbc.update("UPDATE tasks SET delivery_deadline=? WHERE id=?", now.minusHours(23), id);
        timeouts.processTimeouts(now);
        timeouts.processTimeouts(now);
        assertThat(order(id)).isEqualTo("FROZEN");
        negotiations.propose(owner, id, new ProposeNegotiationRequest("取消"));
        jdbc.update("UPDATE tasks SET delivery_deadline=? WHERE id=?", now.minusDays(1), id);
        timeouts.processTimeouts(now);
        timeouts.processTimeouts(now);
        assertThat(order(id)).isEqualTo("REFUNDED");
        assertThat(state(id)).isEqualTo("CANCELLED");
        assertThat(eventCount(id, "CANCELLED")).isOne();
        var detail = records.readRecord(id, provider);
        assertThat(detail.negotiations().get(0).expiryReason()).isEqualTo(NegotiationExpiry.CANCELLED);
        await().atMost(Duration.ofSeconds(5)).untilAsserted(() -> {
            String sql = "SELECT COUNT(*) FROM notifications WHERE related_type='TASK'"
                    + " AND related_id=? AND type=?";
            assertThat(count(sql, id, "DELIVERY_REMINDER")).isOne();
            assertThat(count(sql, id, "DELIVERY_OVERDUE")).isEqualTo(2);
            assertThat(count(sql, id, "DELIVERY_TIMEOUT_CANCELLED")).isEqualTo(2);
            assertThat(count(sql + " AND negotiation_id=?", id, "NEGOTIATION_REQUESTED",
                    detail.negotiations().get(0).id())).isOne();
        });
    }

    @ParameterizedTest
    @CsvSource({"-1,CANCELLED", "0,TIMEOUT", "1,TIMEOUT"})
    void delayedScanPreservesTheFirstExpiry(int offsetHours, NegotiationExpiry reason) {
        UUID id = startTask();
        var release = negotiations.propose(provider, id, new ProposeNegotiationRequest("无法继续"));
        var now = LocalDateTime.now().withNano(0);
        var expires = now.minusHours(2);
        var cancellation = expires.plusHours(offsetHours);
        jdbc.update("UPDATE tasks SET delivery_deadline=? WHERE id=?", cancellation.minusHours(24), id);
        jdbc.update("UPDATE task_negotiations SET created_at=?,expires_at=? WHERE id=?",
                expires.minusHours(24), expires, release.id());

        var beforeScan = records.readRecord(id, owner).negotiations().get(0);
        assertThat(beforeScan.status()).isEqualTo(NegotiationStatus.EXPIRED);
        assertThat(beforeScan.expiryReason()).isEqualTo(reason);
        assertThat(beforeScan.handledAt()).isEqualTo(offsetHours < 0 ? cancellation : expires);
        timeouts.processTimeouts(now);
        assertThat(state(id)).isEqualTo("CANCELLED");
        assertThat(order(id)).isEqualTo("REFUNDED");
        assertThat(records.readRecord(id, owner).negotiations()).containsExactly(beforeScan);
    }

    @Test
    void delayedScanCannotAllowActionsAfterTheCancellationDeadline() {
        UUID id = startTask();
        var form = new ProposeNegotiationRequest("无法继续");
        var request = negotiations.propose(provider, id, form);
        jdbc.update("UPDATE tasks SET delivery_deadline=NOW()-INTERVAL 1 DAY WHERE id=?", id);
        assertThat(tasks.pendingCount(owner)).isZero();
        assertThat(tasks.pendingCount(provider)).isZero();
        var accept = new HandleNegotiationRequest(NegotiationAction.ACCEPT, null);
        assertThatThrownBy(() -> negotiations.handle(owner, id, request.id(), accept))
                .isInstanceOf(BusinessException.class).hasMessageContaining("逾期");
        assertThatThrownBy(() -> completion.submitCompletionProof(provider, id, new SubmitCompletionRequest("补交")))
                .isInstanceOf(BusinessException.class).hasMessageContaining("逾期");
        assertThatThrownBy(() -> disputes.open(owner, id, "超时", List.of()))
                .isInstanceOf(BusinessException.class).hasMessageContaining("逾期");
        timeouts.processTimeouts(LocalDateTime.now());
        assertThat(state(id)).isEqualTo("CANCELLED");
        assertThat(order(id)).isEqualTo("REFUNDED");
    }
}
