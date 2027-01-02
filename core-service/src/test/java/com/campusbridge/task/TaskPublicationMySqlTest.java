package com.campusbridge.task;

import com.campusbridge.account.enums.UserRole;
import com.campusbridge.common.enums.Campus;
import com.campusbridge.common.error.BusinessException;
import com.campusbridge.common.error.ErrorCode;
import com.campusbridge.governance.service.ReviewTicketService;
import com.campusbridge.payment.service.PointService;
import com.campusbridge.task.dto.request.CreateTaskRequest;
import com.campusbridge.task.dto.request.SaveTaskDraftRequest;
import com.campusbridge.task.enums.CancellationReason;
import com.campusbridge.task.enums.MatchingMode;
import com.campusbridge.task.enums.RewardType;
import com.campusbridge.task.enums.TaskCategory;
import com.campusbridge.task.enums.TaskStatus;
import com.campusbridge.task.service.TaskDraftService;
import com.campusbridge.task.service.TaskTimeoutService;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import static com.campusbridge.support.BusinessAssertions.assertRejected;
import static com.campusbridge.support.ConcurrentActions.assertSingleWinner;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.awaitility.Awaitility.await;

class TaskPublicationMySqlTest extends TaskMySqlSupport {
    @Autowired private TaskDraftService drafts;
    @Autowired private PointService points;
    @Autowired private ReviewTicketService tickets;
    @Autowired private TaskTimeoutService timeouts;

    @Test
    void draftCrudIsPrivateAndPublicationUsesTheSubmittedFormalFields() {
        var first = drafts.create(asVerified(owner), draftForm());
        var second = drafts.create(asVerified(owner), draftForm());
        assertThat(drafts.list(asVerified(owner))).extracting(draft -> draft.id())
                .containsExactly(second.id(), first.id());
        assertThat(drafts.list(asVerified(provider))).isEmpty();
        assertThat(drafts.get(asVerified(owner), first.id()).rewardType()).isEqualTo(RewardType.ONLINE);
        var cleared = new SaveTaskDraftRequest(null, null, "新标题", null, null, null, null, null,
                null, null, null, null, null, null, null);
        assertThat(first.draftVersion()).isOne();
        var saved = drafts.update(asVerified(owner), first.id(), first.draftVersion(), cleared);
        assertThat(saved.rewardType()).isNull();
        assertThat(saved.draftVersion()).isEqualTo(2);
        assertThat(drafts.get(asVerified(owner), first.id()).title()).isEqualTo("新标题");

        for (Runnable denied : List.<Runnable>of(
                () -> drafts.get(asVerified(provider), first.id()),
                () -> drafts.update(asVerified(provider), first.id(), 1, cleared),
                () -> drafts.delete(asVerified(provider), first.id(), 1),
                () -> drafts.publish(asVerified(provider), first.id(), 1, form()))) {
            assertRejected(ErrorCode.TASK_NOT_FOUND, denied);
        }
        drafts.delete(asVerified(owner), second.id(), second.draftVersion());
        assertThat(count("SELECT COUNT(*) FROM tasks WHERE requester_id=?", owner)).isZero();
        assertThat(count("SELECT COUNT(*) FROM payment_orders WHERE payer_id=?", owner)).isZero();
        var task = drafts.publish(asVerified(owner), first.id(), saved.draftVersion(), form());
        assertThat(task.title()).isEqualTo(form().title());
        assertThat(task.status()).isEqualTo(TaskStatus.OPEN);
        assertThat(order(task.id())).isEqualTo("FROZEN");
        assertThat(drafts.list(asVerified(owner))).isEmpty();
    }

    @Test
    void staleDraftCannotOverwriteDeleteOrPublishANewerSave() {
        var seen = drafts.create(asVerified(owner), draftForm());
        var revised = new SaveTaskDraftRequest(null, null, "新版需求", null, null, null, null, null,
                null, null, null, null, null, null, null);
        var saved = drafts.update(asVerified(owner), seen.id(), seen.draftVersion(), revised);
        for (Runnable stale : List.<Runnable>of(
                () -> drafts.update(asVerified(owner), seen.id(), seen.draftVersion(), draftForm()),
                () -> drafts.delete(asVerified(owner), seen.id(), seen.draftVersion()),
                () -> drafts.publish(asVerified(owner), seen.id(), seen.draftVersion(), form()))) {
            assertRejected(ErrorCode.RESOURCE_CONFLICT, stale);
        }
        var current = drafts.get(asVerified(owner), seen.id());
        assertThat(current.title()).isEqualTo("新版需求");
        assertThat(current.draftVersion()).isEqualTo(saved.draftVersion());
        assertThat(count("SELECT COUNT(*) FROM tasks WHERE requester_id=?", owner)).isZero();
        assertThat(count("SELECT COUNT(*) FROM payment_orders WHERE payer_id=?", owner)).isZero();
    }

    @Test
    void publishingTheSameDraftConcurrentlyCreatesOneTask() throws Exception {
        UUID draft = drafts.create(asVerified(owner), draftForm()).id();
        assertSingleWinner(() -> drafts.publish(asVerified(owner), draft, 1, form()),
                () -> drafts.publish(asVerified(owner), draft, 1, form()),
                ErrorCode.TASK_NOT_FOUND);
        assertThat(count("SELECT COUNT(*) FROM tasks WHERE requester_id=?", owner)).isOne();
        assertThat(count("SELECT COUNT(*) FROM payment_orders WHERE payer_id=?", owner)).isOne();
        assertThat(drafts.list(asVerified(owner))).isEmpty();
    }

    @Test
    void privateContactsAreAllowedWithoutWeakeningPublicOrRedLineChecks() {
        var caller = asVerified(owner);
        var mode = MatchingMode.DIRECT_ACCEPT;
        String contact = "联系 student@example.test";
        assertThatThrownBy(() -> tasks.createTask(caller, form(contact, mode, contact)))
                .isInstanceOf(BusinessException.class).hasMessage("公开内容里不能留联系方式，请删除后再提交");
        assertThatThrownBy(() -> tasks.createTask(caller, form("签到", mode, "代考")))
                .isInstanceOf(BusinessException.class).hasMessage(ErrorCode.CONTENT_BLOCKED.getDefaultMessage());
        UUID open = tasks.createTask(caller, form("取书", mode, contact)).id();
        assertThat(state(open)).isEqualTo("OPEN");
        assertThat(tasks.getTaskDetail(open, provider).routeHint()).isNull();
        UUID pending = tasks.createTask(caller, form("签到", mode, contact)).id();
        assertThat(state(pending)).isEqualTo("PENDING_REVIEW");
    }

    @Test
    void reviewDecisionsAndWithdrawalKeepOneEscrowOrderPerTask() {
        UUID admin = fundedUser(UserRole.ADMIN);
        UUID draft = drafts.create(asVerified(owner), draftForm()).id();
        assertRejected(ErrorCode.CONTENT_BLOCKED, () -> drafts.publish(asVerified(owner), draft, 1,
                form("13900001111", MatchingMode.DIRECT_ACCEPT)));
        assertThat(drafts.get(asVerified(owner), draft)).isNotNull();
        var pending = form("签到", MatchingMode.DIRECT_ACCEPT);
        UUID approval = drafts.publish(asVerified(owner), draft, 1, pending).id();
        assertThat(drafts.list(asVerified(owner))).isEmpty();
        assertThat(order(approval)).isEqualTo("FROZEN");
        tickets.decide(pendingTicket(approval), admin, true, null);
        assertThat(state(approval)).isEqualTo("OPEN");
        assertThat(order(approval)).isEqualTo("FROZEN");

        UUID rejection = tasks.createTask(asVerified(owner), pending).id();
        tickets.decide(pendingTicket(rejection), admin, false, "超出服务范围");
        assertThat(state(rejection)).isEqualTo("REJECTED");
        assertThat(order(rejection)).isEqualTo("REFUNDED");
        assertThat(count("SELECT COUNT(*) FROM payment_orders WHERE biz_id=?", rejection)).isOne();

        UUID withdrawal = tasks.createTask(asVerified(owner), pending).id();
        tasks.cancelTask(owner, withdrawal);
        assertThat(ticketState(withdrawal)).isEqualTo("CANCELLED");
        assertThat(order(withdrawal)).isEqualTo("REFUNDED");
    }

    @Test
    void insufficientFundsWithExistingEscrowRejectsTheLargestAmountWithoutChangingBalances() {
        tasks.createTask(asVerified(owner), form());
        var before = points.account(owner);
        var request = new CreateTaskRequest(TaskCategory.ERRAND, null, "取书", "从图书馆取书", Campus.仙林, "一楼",
                null, LocalDateTime.now().plusDays(1), LocalDateTime.now().plusDays(2),
                RewardType.ONLINE, null, "送到服务台", false, null, Integer.MAX_VALUE);
        assertRejected(ErrorCode.INSUFFICIENT_POINTS, () -> tasks.createTask(asVerified(owner), request));
        assertThat(points.account(owner)).isEqualTo(before);
        assertThat(count("SELECT COUNT(*) FROM tasks WHERE requester_id=?", owner)).isOne();
        assertThat(count("SELECT COUNT(*) FROM payment_orders WHERE payer_id=?", owner)).isOne();
        assertThat(count("SELECT COUNT(*) FROM point_transactions WHERE user_id=?", owner)).isOne();
    }

    @Test
    void fundsAndVerificationFailuresLeaveNoPublishedTask() {
        UUID unverified = fundedUser(UserRole.USER);
        assertRejected(ErrorCode.VERIFICATION_REQUIRED,
                () -> drafts.create(asCaller(unverified, UserRole.USER, false), draftForm()));
        UUID draft = drafts.create(asVerified(owner), draftForm()).id();
        jdbc.update("UPDATE point_accounts SET balance=0 WHERE user_id=?", owner);
        assertRejected(ErrorCode.INSUFFICIENT_POINTS, () -> drafts.publish(asVerified(owner), draft, 1, form()));
        assertThat(drafts.get(asVerified(owner), draft)).isNotNull();
        assertThat(count("SELECT COUNT(*) FROM tasks WHERE requester_id=?", owner)).isZero();
        assertThat(count("SELECT COUNT(*) FROM payment_orders WHERE payer_id=?", owner)).isZero();
    }

    @Test
    void editPreservesEscrowAndReviewVersionsAndRejectionIsFinal() {
        UUID admin = fundedUser(UserRole.ADMIN);
        UUID id = tasks.createTask(asVerified(owner), form("签到", MatchingMode.APPLICATION)).id();
        UUID first = pendingTicket(id);
        tickets.decide(first, admin, true, null);
        assertRejected(ErrorCode.TASK_STATE_CONFLICT, () -> tasks.edit(asVerified(owner), id, edit("改金额", 1, 30)));
        var edited = tasks.edit(asVerified(owner), id, edit("请核对签到路线", 1, 12));
        assertThat(edited.termsVersion()).isEqualTo(2);
        assertThat(edited.status()).isEqualTo(TaskStatus.PENDING_REVIEW);
        assertThat(edited.routeHint()).isNull();
        assertThat(order(id)).isEqualTo("FROZEN");
        assertRejected(ErrorCode.RESOURCE_CONFLICT, () -> tickets.decide(first, admin, true, null));
        UUID second = pendingTicket(id);
        assertThat(second).isNotEqualTo(first);
        tickets.decide(second, admin, false, "不符合要求");
        assertRejected(ErrorCode.TASK_STATE_CONFLICT, () -> tasks.edit(asVerified(owner), id, edit("再次修改", 2, 12)));
        assertRejected(ErrorCode.TASK_STATE_CONFLICT, () -> tasks.cancelTask(owner, id));
        expire(id);
        timeouts.processTimeouts(LocalDateTime.now());
        assertThat(state(id)).isEqualTo("REJECTED");
        assertThat(tasks.getTaskDetail(id, owner).rejectionReason()).isEqualTo("不符合要求");
        assertThat(order(id)).isEqualTo("REFUNDED");
        assertThat(tasks.pendingCount(owner)).isZero();
        assertThat(count("SELECT COUNT(*) FROM payment_orders WHERE biz_id=?", id)).isOne();
        assertThat(count("SELECT COUNT(*) FROM point_transactions WHERE user_id=?", owner)).isEqualTo(2);
    }

    @Test
    void recruitmentScanClosesApplicationsAndReviewTicketsOnceAtTheDeadline() {
        var deadline = LocalDateTime.now().plusDays(1);
        var free = new CreateTaskRequest(TaskCategory.ERRAND, MatchingMode.APPLICATION, "帮忙取书", "图书馆取书",
                Campus.仙林, "一楼", null, deadline, deadline.plusDays(1), RewardType.FREE, null, "送到服务台",
                false, null, null);
        UUID open = tasks.createTask(asVerified(owner), free).id();
        UUID application = apply(open, provider);
        UUID review = tasks.createTask(asVerified(owner), form("签到", MatchingMode.APPLICATION)).id();
        var cutoff = LocalDateTime.now().withNano(0);
        jdbc.update("UPDATE tasks SET deadline=? WHERE id IN (?,?)", cutoff, open, review);

        timeouts.processTimeouts(cutoff.minusSeconds(1));
        assertThat(state(open)).isEqualTo("OPEN");
        assertThat(state(review)).isEqualTo("PENDING_REVIEW");
        assertThat(order(review)).isEqualTo("FROZEN");

        timeouts.processTimeouts(cutoff);
        timeouts.processTimeouts(cutoff);
        for (UUID id : List.of(open, review)) {
            var task = tasks.getTaskDetail(id, owner);
            assertThat(task.status()).isEqualTo(TaskStatus.CANCELLED);
            assertThat(task.cancellationReason()).isEqualTo(CancellationReason.RECRUITMENT_TIMEOUT);
            assertThat(task.cancelledAt()).isEqualTo(cutoff);
            assertThat(eventCount(id, "CANCELLED")).isOne();
        }
        assertThat(text("SELECT status FROM task_applications WHERE id=?", application)).isEqualTo("CANCELLED");
        assertThat(ticketState(review)).isEqualTo("CANCELLED");
        assertThat(count("SELECT COUNT(*) FROM payment_orders WHERE biz_id=?", open)).isZero();
        assertThat(order(review)).isEqualTo("REFUNDED");
        assertThat(count("SELECT COUNT(*) FROM point_transactions WHERE user_id=?", owner)).isEqualTo(2);
        await().untilAsserted(() -> {
            assertThat(jdbc.queryForList("SELECT related_id FROM notifications"
                    + " WHERE receiver_id=? AND type='OPEN_TIMEOUT_CANCELLED'", UUID.class, owner))
                    .containsExactlyInAnyOrder(open, review);
            assertThat(count("SELECT COUNT(*) FROM notifications WHERE receiver_id=?"
                    + " AND type='APPLICATION_CANCELLED' AND application_id=?", provider, application)).isOne();
        });
    }

    @Test
    void expiredRecruitmentCancelsEvenIfApprovalOrApplicationArrivesFirst() {
        UUID id = recruiting();
        expire(id);
        assertRejected(ErrorCode.TASK_DEADLINE_EXPIRED, () -> apply(id, provider));
        assertThat(order(id)).isEqualTo("REFUNDED");
        UUID review = tasks.createTask(asVerified(owner), form("签到", MatchingMode.APPLICATION)).id();
        UUID ticket = pendingTicket(review);
        expire(review);
        UUID admin = fundedUser(UserRole.ADMIN);
        assertRejected(ErrorCode.TASK_DEADLINE_EXPIRED, () -> tickets.decide(ticket, admin, true, null));
        assertThat(state(review)).isEqualTo("CANCELLED");
        assertThat(ticketState(review)).isEqualTo("CANCELLED");
        assertThat(order(review)).isEqualTo("REFUNDED");
    }

    @Test
    void invalidDeliveryDeadlinesCannotFreezeFunds() {
        var recruitment = LocalDateTime.now().plusDays(1);
        for (var deadline : List.of(recruitment, recruitment.minusMinutes(1), recruitment.plusDays(30))) {
            var request = new CreateTaskRequest(TaskCategory.ERRAND, null, "取书", "图书馆取书", Campus.仙林, "一楼",
                    null, recruitment, deadline, RewardType.ONLINE, null, "送到服务台", false, null, 12);
            assertRejected(ErrorCode.VALIDATION_FAILED, () -> tasks.createTask(asVerified(owner), request));
        }
        assertThat(count("SELECT COUNT(*) FROM payment_orders WHERE payer_id=?", owner)).isZero();
    }

    private String ticketState(UUID id) {
        return text("SELECT status FROM content_review_tickets WHERE target_type='TASK' AND target_id=?", id);
    }

    private SaveTaskDraftRequest draftForm() {
        return new SaveTaskDraftRequest(null, null, null, null, null, null, null, null, null, RewardType.ONLINE,
                null, null, null, null, null);
    }
}
