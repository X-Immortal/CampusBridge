package com.campusbridge.core.integration;

import com.campusbridge.core.account.enums.UserRole;
import com.campusbridge.core.common.BusinessException;
import com.campusbridge.core.common.ErrorCode;
import com.campusbridge.core.governance.service.ReviewTicketService;
import com.campusbridge.core.task.dto.request.CreateTaskApplicationRequest;
import com.campusbridge.core.task.dto.request.CreateTaskRequest;
import com.campusbridge.core.task.dto.request.ResendTaskRequest;
import com.campusbridge.core.task.dto.request.SaveTaskDraftRequest;
import com.campusbridge.core.task.dto.request.SubmitCompletionRequest;
import com.campusbridge.core.task.dto.request.UpdateTaskRequest;
import com.campusbridge.core.task.enums.ApplicationStatus;
import com.campusbridge.core.task.enums.DisputeRuling;
import com.campusbridge.core.task.enums.MatchingMode;
import com.campusbridge.core.task.enums.RewardType;
import com.campusbridge.core.task.enums.TaskCategory;
import com.campusbridge.core.task.enums.TaskStatus;
import com.campusbridge.core.task.service.CompletionService;
import com.campusbridge.core.task.service.DisputeService;
import com.campusbridge.core.task.service.TaskApplicationService;
import com.campusbridge.core.task.spi.TaskReportHandler;
import com.campusbridge.core.task.service.TaskService;
import com.campusbridge.core.task.service.TaskTimeoutService;
import java.time.LocalDateTime;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.awaitility.Awaitility.await;

@SpringBootTest
@ActiveProfiles("test")
@EnabledIfEnvironmentVariable(named = "CAMPUSBRIDGE_TEST_MYSQL_URL", matches = ".+")
class TaskConsistencyMySqlTest implements TestCaller {
    @Autowired private JdbcTemplate jdbc;
    @Autowired private TaskService tasks;
    @Autowired private TaskApplicationService matching;
    @Autowired private CompletionService completion;
    @Autowired private DisputeService disputes;
    @Autowired private TaskTimeoutService timeouts;
    @Autowired private TaskReportHandler reports;
    @Autowired private ReviewTicketService tickets;
    private long owner;
    private long provider;

    @DynamicPropertySource
    static void mysql(DynamicPropertyRegistry p) {
        TaskBrowseMySqlTest.mysql(p);
    }

    @BeforeEach
    void users() {
        assertThat(jdbc.queryForObject("SELECT DATABASE()", String.class)).endsWith("_test");
        owner = user(true, false);
        provider = user(true, false);
    }

    @Test
    void draftIsPrivateUntilPublishAndCopyRetainsTheSource() {
        var draft = tasks.saveDraft(asVerified(owner), draftForm());
        assertThat(draft.status()).isEqualTo(TaskStatus.DRAFT);
        assertThatThrownBy(() -> tasks.getTaskDetail(draft.id(), provider)).isInstanceOf(BusinessException.class);
        assertThat(count("SELECT COUNT(*) FROM payment_orders WHERE biz_id=?", draft.id())).isZero();
        var published = tasks.publishDraft(asVerified(owner), draft.id(), form());
        assertThat(order(published.id())).isEqualTo("FROZEN");
        tasks.cancelTask(owner, draft.id(), "无需取件");
        assertThat(order(draft.id())).isEqualTo("REFUNDED");
        var copy = tasks.resendTask(asVerified(owner), draft.id(),
                new ResendTaskRequest(LocalDateTime.now().plusDays(2)));
        assertThat(copy.id()).isNotEqualTo(draft.id());
        assertThat(copy.sourceTaskId()).isEqualTo(draft.id());
        assertThat(copy.title()).isEqualTo(published.title());
        assertThat(order(copy.id())).isEqualTo("FROZEN");
        assertThat(state(draft.id())).isEqualTo("CANCELLED");
        expire(draft.id());
        assertThatThrownBy(() -> tasks.resendTask(asVerified(owner), draft.id(),
                new ResendTaskRequest(LocalDateTime.now().minusDays(1))))
                .isInstanceOf(BusinessException.class);
        var next = tasks.resendTask(asVerified(owner), draft.id(),
                new ResendTaskRequest(LocalDateTime.now().plusDays(3)));
        assertThat(next.sourceTaskId()).isEqualTo(draft.id());
    }

    @Test
    void fundsAndVerificationFailuresLeaveNoPublishedTask() {
        long unverified = user(false, false);
        assertThatThrownBy(() -> tasks.saveDraft(asCaller(unverified, UserRole.USER, false), draftForm()))
                .isInstanceOfSatisfying(BusinessException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.VERIFICATION_REQUIRED));
        jdbc.update("UPDATE point_accounts SET balance=0 WHERE user_id=?", owner);
        assertThatThrownBy(() -> tasks.createTask(asVerified(owner), form())).isInstanceOf(BusinessException.class);
        assertThat(count("SELECT COUNT(*) FROM tasks WHERE requester_id=?", owner)).isZero();
        assertThat(count("SELECT COUNT(*) FROM payment_orders WHERE payer_id=?", owner)).isZero();
    }

    @Test
    void editingRunsContentCheckAndWithdrawalClosesTicketAndRefundsExactlyOnce() {
        long id = tasks.createTask(asVerified(owner), form()).id();
        assertThatThrownBy(() -> tasks.updateTask(asVerified(owner), id, editForm("帮忙取书", "13900001111")))
                .isInstanceOf(BusinessException.class);
        assertThat(state(id)).isEqualTo("OPEN");
        assertThat(tasks.updateTask(asVerified(owner), id, editForm("签到", null)).status())
                .isEqualTo(TaskStatus.PENDING_REVIEW);
        assertThat(count("SELECT COUNT(*) FROM payment_orders WHERE biz_id=?", id)).isOne();
        assertThat(count("SELECT frozen_balance FROM point_accounts WHERE user_id=?", owner)).isEqualTo(12);
        assertThat(ticketState(id)).isEqualTo("PENDING");
        tasks.cancelTask(owner, id, "不再发布");
        assertThat(ticketState(id)).isEqualTo("CANCELLED");
        assertThat(order(id)).isEqualTo("REFUNDED");
    }

    @Test
    void approvalReusesTheEscrowAndRejectionOfAnEditRefundsIt() {
        long id = tasks.createTask(asVerified(owner), form("签到", MatchingMode.DIRECT_ACCEPT)).id();
        long admin = user(false, true);
        tickets.decide(pendingTicket(id), admin, true, null);
        assertThat(state(id)).isEqualTo("OPEN");
        tasks.updateTask(asVerified(owner), id, editForm("签到", null));
        tickets.decide(pendingTicket(id), admin, false, "超出服务范围");
        assertThat(state(id)).isEqualTo("REJECTED");
        assertThat(order(id)).isEqualTo("REFUNDED");
        assertThat(count("SELECT COUNT(*) FROM payment_orders WHERE biz_id=?", id)).isOne();
        assertThat(count("SELECT balance FROM point_accounts WHERE user_id=?", owner)).isEqualTo(100);
    }

    @Test
    void rejectedEditCancelsApplicationsAndReopeningAllowsResubmissionOnTheSameTask() {
        long admin = user(false, true);
        long id = tasks.createTask(asVerified(owner), form("帮忙取书", MatchingMode.APPLICATION)).id();
        var original = matching.createApplication(asVerified(provider), id,
                new CreateTaskApplicationRequest("可以协助"));
        long other = user(true, false);
        var withdrawn = matching.createApplication(asVerified(other), id,
                new CreateTaskApplicationRequest("顺路"));
        matching.withdrawApplication(other, withdrawn.getId());
        tasks.updateTask(asVerified(owner), id, editForm("签到", null));
        assertThat(matching.listMyApplications(provider)).singleElement().satisfies(view -> {
            assertThat(view.application().status()).isEqualTo(ApplicationStatus.PENDING);
            assertThat(view.task().status()).isEqualTo(TaskStatus.PENDING_REVIEW);
        });
        tickets.decide(pendingTicket(id), admin, false, "请修改后提交");
        assertCancelledApplication(provider, original.getId(), TaskStatus.REJECTED);
        assertThat(matching.listMyApplications(other).get(0).application().status())
                .isEqualTo(ApplicationStatus.WITHDRAWN);
        assertThat(order(id)).isEqualTo("REFUNDED");

        assertThat(tasks.updateTask(asVerified(owner), id, editForm("帮忙取书", "请从北门取书")).status())
                .isEqualTo(TaskStatus.OPEN);
        assertThat(jdbc.queryForList("SELECT status FROM payment_orders WHERE biz_id=? ORDER BY id", String.class, id))
                .containsExactly("REFUNDED", "FROZEN");
        assertThat(count("SELECT frozen_balance FROM point_accounts WHERE user_id=?", owner)).isEqualTo(12);
        var resubmitted = matching.createApplication(asVerified(provider), id,
                new CreateTaskApplicationRequest("仍可协助"));
        assertThat(resubmitted.getId()).isEqualTo(original.getId());
        assertThat(resubmitted.getHandledAt()).isNull();
        assertThat(resubmitted.getStatus()).isEqualTo(ApplicationStatus.PENDING);
    }

    @ParameterizedTest
    @org.junit.jupiter.params.provider.ValueSource(booleans = {false, true})
    void cancellingRecruitmentKeepsTheApplicationVisibleToItsApplicant(boolean report) {
        long id = tasks.createTask(asVerified(owner), form("帮忙取书", MatchingMode.APPLICATION)).id();
        var original = matching.createApplication(asVerified(provider), id,
                new CreateTaskApplicationRequest("可以协助"));
        if (report) {
            reports.punish(id, user(false, true), "举报成立");
        } else {
            tasks.cancelTask(owner, id, "无需再取");
        }
        assertCancelledApplication(provider, original.getId(), TaskStatus.CANCELLED);
        assertThatThrownBy(() -> tasks.getTaskDetail(id, provider)).isInstanceOf(BusinessException.class);
    }

    private void assertCancelledApplication(long applicant, long applicationId, TaskStatus status) {
        assertThat(matching.listMyApplications(applicant)).singleElement().satisfies(view -> {
            assertThat(view.application().id()).isEqualTo(applicationId);
            assertThat(view.application().status()).isEqualTo(ApplicationStatus.CANCELLED);
            assertThat(view.application().handledAt()).isNotNull();
            assertThat(view.task().status()).isEqualTo(status);
            assertThat(view.task().campus()).isEqualTo("东校区");
            assertThat(view.task().rewardAmount()).isEqualTo(12);
            assertThat(view.task().routeHint()).isNull();
        });
    }

    @Test
    void creditFailureRollsBackCompletionPaymentAndHistoryTogether() {
        long id = tasks.createTask(asVerified(owner), form()).id();
        long fid = matching.acceptDirect(asVerified(provider), id).getId();
        completion.submitCompletionProof(provider, id, new SubmitCompletionRequest("已完成"));
        jdbc.update("DELETE FROM user_credits WHERE user_id=?", provider);
        assertThatThrownBy(() -> completion.confirmCompletion(owner, id)).isInstanceOf(BusinessException.class);
        assertThat(state(id)).isEqualTo("IN_PROGRESS");
        assertThat(text("SELECT status FROM task_fulfillments WHERE id=?", fid)).isEqualTo("PENDING_CONFIRMATION");
        assertThat(order(id)).isEqualTo("FROZEN");
        assertThat(count("SELECT balance FROM point_accounts WHERE user_id=?", provider)).isEqualTo(100);
        assertThat(eventCount(id, "COMPLETION_CONFIRMED")).isZero();
        jdbc.update("INSERT INTO user_credits(user_id) VALUES(?)", provider);
        completion.confirmCompletion(owner, id);
        assertThat(order(id)).isEqualTo("SETTLED");
    }

    private long pendingTicket(long id) {
        return count("SELECT id FROM content_review_tickets WHERE target_id=? AND target_type='TASK'"
                + " AND status='PENDING'", id);
    }

    @Test
    void simultaneousDirectAcceptAndConfirmationHaveExactlyOneWinner() throws Exception {
        long rival = user(true, false);
        long id = tasks.createTask(asVerified(owner), form()).id();
        assertThatThrownBy(() -> matching.acceptDirect(asVerified(owner), id)).isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> matching.acceptDirect(asCaller(user(false, false), UserRole.USER, false), id))
                .isInstanceOf(BusinessException.class);
        race(() -> matching.acceptDirect(asVerified(provider), id), () -> matching.acceptDirect(asVerified(rival), id));
        assertThat(count("SELECT COUNT(*) FROM task_fulfillments WHERE task_id=?", id)).isOne();
        long winner = count("SELECT provider_id FROM task_fulfillments WHERE task_id=?", id);
        assertThatThrownBy(() -> tasks.cancelTask(owner, id, "取消")).isInstanceOf(BusinessException.class);
        reports.punish(id, owner, "下架");
        assertThat(state(id)).isEqualTo("IN_PROGRESS");
        var first = completion.submitCompletionProof(winner, id, new SubmitCompletionRequest("第一份交付"));
        completion.rejectCompletion(owner, id, "缺少第二页");
        var second = completion.submitCompletionProof(winner, id, new SubmitCompletionRequest("第二份交付"));
        assertThat(first.getFulfillmentId()).isEqualTo(second.getFulfillmentId());
        assertThat(text("SELECT reject_reason FROM completion_proofs WHERE id=?", first.getId())).isEqualTo("缺少第二页");
        race(() -> completion.confirmCompletion(owner, id), () -> completion.confirmCompletion(owner, id));
        assertThat(state(id)).isEqualTo("COMPLETED");
        assertThat(order(id)).isEqualTo("SETTLED");
        assertThat(count("SELECT balance FROM point_accounts WHERE user_id=?", winner)).isEqualTo(112);
        assertThat(count("SELECT COUNT(*) FROM credit_records WHERE source_type='FULFILLMENT' AND source_id=?",
                first.getFulfillmentId())).isEqualTo(2);
    }

    @Test
    void simultaneousCandidateSelectionRejectsOthersAndAllowsReapplicationAfterExit() throws Exception {
        long id = tasks.createTask(asVerified(owner), form("帮忙取书", MatchingMode.APPLICATION)).id();
        long other = user(true, false);
        var msg = new CreateTaskApplicationRequest("可以帮忙");
        var a = matching.createApplication(asVerified(provider), id, msg);
        var b = matching.createApplication(asVerified(other), id, msg);
        assertThat(matching.listApplications(owner, id)).hasSize(2);
        assertThatThrownBy(() -> matching.createApplication(asVerified(provider), id, msg))
                .isInstanceOf(BusinessException.class);
        race(() -> matching.acceptApplication(owner, id, a.getId()), () -> matching.acceptApplication(owner, id,
                b.getId()));
        assertThat(count("SELECT COUNT(*) FROM task_applications WHERE task_id=? AND status='REJECTED'", id)).isOne();
        long winner = count("SELECT provider_id FROM task_fulfillments WHERE task_id=?", id);
        assertThat(completion.withdrawFromTask(winner, id, "退出").routeHint()).isNull();
        assertThat(count("SELECT COUNT(*) FROM tasks WHERE id=? AND current_fulfillment_id IS NULL", id)).isOne();
        assertThat(matching.createApplication(asVerified(provider), id, msg).getId()).isEqualTo(a.getId());
        assertThat(matching.createApplication(asVerified(other), id, msg).getId()).isEqualTo(b.getId());
        assertThat(count("SELECT COUNT(*) FROM task_applications WHERE task_id=? AND status='PENDING'", id))
                .isEqualTo(2);
        matching.withdrawApplication(other, b.getId());
        assertThat(text("SELECT status FROM task_applications WHERE id=?", b.getId())).isEqualTo("WITHDRAWN");
    }

    @ParameterizedTest
    @CsvSource({"3,false,OPEN,FROZEN,0", "10,false,OPEN,FROZEN,-6", "10,true,CANCELLED,REFUNDED,-6"})
    void withdrawalAppliesTimeWindowAndRefundsOnlyAfterDeadline(int minutes, boolean expired, String taskState,
                                                               String paymentState, int delta) {
        long id = tasks.createTask(asVerified(owner), form()).id();
        var row = matching.acceptDirect(asVerified(provider), id);
        jdbc.update("UPDATE task_fulfillments SET accepted_at=DATE_SUB(NOW(),INTERVAL ? MINUTE) WHERE id=?",
                minutes, row.getId());
        if (expired) {
            expire(id);
        }
        completion.withdrawFromTask(provider, id, "无法继续");
        assertThat(state(id)).isEqualTo(taskState);
        assertThat(order(id)).isEqualTo(paymentState);
        assertThat(text("SELECT status FROM task_fulfillments WHERE id=?", row.getId())).isEqualTo("WITHDRAWN");
        assertThat(credit(provider)).isEqualTo(delta);
    }

    @ParameterizedTest
    @CsvSource({"FAVOR_PROVIDER,DISPUTE_COMPLETED,COMPLETED,SETTLED,2,4",
            "PROVIDER_BREACH,TERMINATED_PROVIDER_BREACH,TERMINATED,REFUNDED,0,-15",
            "REQUESTER_BREACH_SETTLED,DISPUTE_COMPLETED,COMPLETED,SETTLED,-15,4",
            "REQUESTER_BREACH_REFUNDED,TERMINATED_REQUESTER_BREACH,TERMINATED,REFUNDED,-15,0"})
    void disputeSuspendsClockAndResolvesOnlyOnce(DisputeRuling ruling, String end, String taskState,
                                                 String paymentState, int requesterCredit, int providerCredit)
            throws Exception {
        long admin = user(false, true);
        long id = tasks.createTask(asVerified(owner), form()).id();
        long fid = matching.acceptDirect(asVerified(provider), id).getId();
        completion.submitCompletionProof(provider, id, new SubmitCompletionRequest("已交付"));
        ageSubmission(fid);
        long d = disputes.open(owner, id, "交付不符", List.of()).getId();
        assertThatThrownBy(() -> disputes.open(provider, id, "重复", List.of())).isInstanceOf(BusinessException.class);
        disputes.supplement(provider, d, "接收记录", List.of());
        disputes.supplement(owner, d, "交付记录", List.of());
        assertThat(eventCount(id, "DISPUTE_EVIDENCE_ADDED")).isEqualTo(2);
        assertThatThrownBy(() -> disputes.read(asCaller(admin, UserRole.ADMIN, false), d))
                .isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> disputes.supplement(admin, d, "无关", List.of())).isInstanceOf(BusinessException.class);
        disputes.claim(admin, d);
        assertThat(disputes.read(asCaller(admin, UserRole.ADMIN, false), d).submissions()).hasSize(1);
        timeouts.processTimeouts(LocalDateTime.now());
        assertThat(order(id)).isEqualTo("FROZEN");
        race(() -> disputes.resolve(admin, d, ruling, "已核对"), () -> disputes.resolve(admin, d, ruling, "重复裁决"));
        assertThat(text("SELECT status FROM task_fulfillments WHERE id=?", fid)).isEqualTo(end);
        assertThat(state(id)).isEqualTo(taskState);
        assertThat(order(id)).isEqualTo(paymentState);
        assertThat(credit(owner)).isEqualTo(requesterCredit);
        assertThat(credit(provider)).isEqualTo(providerCredit);
        await().atMost(Duration.ofSeconds(5)).untilAsserted(() -> {
            assertThat(count("""
                    SELECT COUNT(*) FROM notifications
                    WHERE type='DISPUTE_RESOLVED' AND receiver_id IN (?, ?)
                    """, owner, provider)).isEqualTo(2);
            assertThat(count("""
                    SELECT COUNT(DISTINCT receiver_id) FROM notifications
                    WHERE type='DISPUTE_RESOLVED' AND receiver_id IN (?, ?) AND related_type='DISPUTE' AND related_id=?
                    """, owner, provider, d)).isEqualTo(2);
        });
    }

    @Test
    void deadlineRejectsEveryRecruitmentCommandAndReminderPrecedesCancellation() {
        long direct = tasks.createTask(asVerified(owner), form()).id();
        long id = tasks.createTask(asVerified(owner), form("帮忙取书", MatchingMode.APPLICATION)).id();
        var application = matching.createApplication(asVerified(provider), id,
                new CreateTaskApplicationRequest("可以协助"));
        expire(direct);
        expire(id);
        assertThatThrownBy(() -> matching.acceptDirect(asVerified(provider), direct))
                .isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> matching.acceptApplication(owner, id, application.getId()))
                .isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> matching.createApplication(asVerified(user(true, false)), id,
                new CreateTaskApplicationRequest("我来"))).isInstanceOf(BusinessException.class);
        timeouts.processTimeouts(LocalDateTime.now());
        timeouts.processTimeouts(LocalDateTime.now());
        String event = "OPEN_TIMEOUT_REMINDER";
        assertThat(eventCount(id, event)).isOne();
        assertThat(state(id)).isEqualTo("OPEN");
        ageReminder(id, event);
        timeouts.processTimeouts(LocalDateTime.now());
        assertThat(state(id)).isEqualTo("CANCELLED");
        assertThat(order(id)).isEqualTo("REFUNDED");
        assertCancelledApplication(provider, application.getId(), TaskStatus.CANCELLED);
    }

    @Test
    void resubmittedProofStartsNewConfirmationWindow() {
        long id = tasks.createTask(asVerified(owner), form()).id();
        long fid = matching.acceptDirect(asVerified(provider), id).getId();
        var proof = new SubmitCompletionRequest("已提交");
        completion.submitCompletionProof(provider, id, proof);
        ageSubmission(fid);
        timeouts.processTimeouts(LocalDateTime.now());
        String event = "CONFIRMATION_TIMEOUT_REMINDER";
        ageReminder(id, event);
        completion.rejectCompletion(owner, id, "请补充");
        completion.submitCompletionProof(provider, id, proof);
        timeouts.processTimeouts(LocalDateTime.now());
        assertThat(eventCount(id, event)).isOne();
        ageSubmission(fid);
        timeouts.processTimeouts(LocalDateTime.now());
        assertThat(eventCount(id, event)).isEqualTo(2);
        assertThat(order(id)).isEqualTo("FROZEN");
        ageReminder(id, event);
        timeouts.processTimeouts(LocalDateTime.now());
        assertThat(state(id)).isEqualTo("COMPLETED");
        assertThat(order(id)).isEqualTo("SETTLED");
    }

    private void race(Runnable a, Runnable b) throws Exception {
        var pool = Executors.newFixedThreadPool(2);
        var start = new CountDownLatch(1);
        try {
            var results = List.of(a, b).stream().map(action -> pool.submit(() -> {
                start.await();
                try {
                    action.run();
                    return true;
                } catch (BusinessException expected) {
                    return false;
                }
            })).toList();
            start.countDown();
            assertThat(List.of(results.get(0).get(15, TimeUnit.SECONDS), results.get(1).get(15, TimeUnit.SECONDS)))
                    .containsExactlyInAnyOrder(true, false);
        } finally {
            pool.shutdownNow();
        }
    }

    private void expire(long id) {
        jdbc.update("UPDATE tasks SET deadline=NOW()-INTERVAL 1 HOUR WHERE id=?", id);
    }

    private void ageSubmission(long fid) {
        jdbc.update("UPDATE task_fulfillments SET submitted_at=NOW()-INTERVAL 25 HOUR WHERE id=?", fid);
    }

    private void ageReminder(long id, String event) {
        jdbc.update("UPDATE task_histories SET created_at=NOW()-INTERVAL 25 HOUR WHERE task_id=? AND event_type=?",
                id, event);
    }

    private long eventCount(long id, String event) {
        return count("SELECT COUNT(*) FROM task_histories WHERE task_id=? AND event_type=?", id, event);
    }

    private long credit(long id) {
        return count("SELECT COALESCE(SUM(change_value),0) FROM credit_records WHERE user_id=?", id);
    }

    private String order(long id) {
        return text("SELECT status FROM payment_orders WHERE biz_id=?", id);
    }

    private String state(long id) {
        return text("SELECT status FROM tasks WHERE id=?", id);
    }

    private String ticketState(long id) {
        return text("SELECT status FROM content_review_tickets WHERE target_type='TASK' AND target_id=?", id);
    }

    private long count(String sql, Object... args) {
        return jdbc.queryForObject(sql, Long.class, args);
    }

    private String text(String sql, Object... args) {
        return jdbc.queryForObject(sql, String.class, args);
    }

    private SaveTaskDraftRequest draftForm() {
        return new SaveTaskDraftRequest(null, null, null, null, null, null, null, null, RewardType.POINTS,
                null, null, null, null, null);
    }

    private CreateTaskRequest form() {
        return form("帮忙取书", MatchingMode.DIRECT_ACCEPT);
    }

    private CreateTaskRequest form(String title, MatchingMode mode) {
        return new CreateTaskRequest(TaskCategory.ERRAND, mode, title, "从图书馆取书", "东校区", "图书馆",
                null, LocalDateTime.now().plusDays(2), RewardType.POINTS, null, "送到服务台", false,
                "到门口领取", 12);
    }

    private UpdateTaskRequest editForm(String title, String routeHint) {
        return new UpdateTaskRequest(title, "从图书馆取书", "东校区", "图书馆", null, routeHint,
                LocalDateTime.now().plusDays(2), null, "送到服务台", false);
    }

    private long user(boolean verified, boolean admin) {
        String key = UUID.randomUUID().toString();
        String email = key + "@example.test";
        jdbc.update("INSERT INTO users(email,password_hash,role) VALUES(?,?,?)", email, "fixture",
                admin ? "ADMIN" : "USER");
        long id = count("SELECT id FROM users WHERE email=?", email);
        jdbc.update("INSERT INTO point_accounts(user_id,balance) VALUES(?,100)", id);
        jdbc.update("INSERT INTO user_credits(user_id) VALUES(?)", id);
        if (verified) {
            jdbc.update("INSERT INTO files(uploader_id,purpose,relative_path,file_name,content_type,size) "
                    + "VALUES(?,'VERIFICATION',?,'proof.png','image/png',1)", id, key);
            jdbc.update("INSERT INTO campus_verifications(user_id,real_name_cipher,student_number_cipher,"
                    + "student_number_hash,school,evidence_file_id,status) "
                    + "SELECT ?,'fixture','fixture',SHA2(?,256),'School',id,'VERIFIED' FROM files"
                    + " WHERE relative_path=?",
                    id, key, key);
        }
        return id;
    }
}
