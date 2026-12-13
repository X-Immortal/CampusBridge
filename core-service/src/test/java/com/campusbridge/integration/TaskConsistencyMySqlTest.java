package com.campusbridge.integration;

import com.campusbridge.task.service.NegotiationService;
import com.campusbridge.task.service.TaskFulfillmentReadService;
import com.campusbridge.task.dto.request.ProposeNegotiationRequest;
import com.campusbridge.task.dto.request.HandleNegotiationRequest;
import com.campusbridge.task.enums.NegotiationAction;
import com.campusbridge.task.enums.NegotiationKind;
import com.campusbridge.task.enums.NegotiationStatus;
import com.campusbridge.task.enums.NegotiationExpiry;
import com.campusbridge.account.enums.UserRole;
import com.campusbridge.common.error.BusinessException;
import com.campusbridge.common.error.ErrorCode;
import com.campusbridge.governance.service.ReviewTicketService;
import com.campusbridge.common.page.PageQuery;
import com.campusbridge.discovery.service.PersonalLedgerService;
import com.campusbridge.task.enums.TaskNextAction;
import com.campusbridge.task.enums.TaskOverviewRole;
import com.campusbridge.task.enums.TaskOverviewSection;
import com.campusbridge.task.dto.request.CreateTaskApplicationRequest;
import com.campusbridge.task.dto.request.CreateTaskRequest;
import com.campusbridge.task.dto.request.SaveTaskDraftRequest;
import com.campusbridge.task.dto.request.SubmitCompletionRequest;
import com.campusbridge.task.enums.ApplicationStatus;
import com.campusbridge.task.enums.DisputeRuling;
import com.campusbridge.task.enums.FulfillmentStatus;
import com.campusbridge.task.entity.FulfillmentHistory;
import com.campusbridge.task.mapper.FulfillmentHistoryMapper;
import com.campusbridge.task.enums.MatchingMode;
import com.campusbridge.task.enums.RewardType;
import com.campusbridge.task.enums.TaskCategory;
import com.campusbridge.task.enums.TaskStatus;
import com.campusbridge.task.service.CompletionService;
import com.campusbridge.task.service.DisputeService;
import com.campusbridge.task.service.TaskApplicationService;
import com.campusbridge.task.spi.TaskReportHandler;
import com.campusbridge.task.service.TaskService;
import com.campusbridge.task.service.TaskDraftService;
import com.campusbridge.task.service.TaskTimeoutService;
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
    @Autowired private NegotiationService negotiations;
    @Autowired private TaskFulfillmentReadService fulfillmentReads;
    @Autowired private PersonalLedgerService ledger;
    @Autowired private TaskDraftService drafts;
    @Autowired private TaskApplicationService matching;
    @Autowired private CompletionService completion;
    @Autowired private DisputeService disputes;
    @Autowired private TaskTimeoutService timeouts;
    @Autowired private FulfillmentHistoryMapper histories;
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
    void draftCrudIsPrivateAndPublicationUsesTheSubmittedFormalFields() {
        var first = drafts.create(asVerified(owner), draftForm());
        var second = drafts.create(asVerified(owner), draftForm());
        assertThat(drafts.list(asVerified(owner))).extracting(draft -> draft.id())
                .containsExactly(second.id(), first.id());
        assertThat(drafts.list(asVerified(provider))).isEmpty();
        assertThat(drafts.get(asVerified(owner), first.id()).rewardType()).isEqualTo(RewardType.ONLINE);
        var cleared = new SaveTaskDraftRequest(null, null, "新标题", null, null, null, null, null,
                null, null, null, null, null, null, null);
        assertThat(drafts.update(asVerified(owner), first.id(), cleared).rewardType()).isNull();
        assertThat(drafts.get(asVerified(owner), first.id()).title()).isEqualTo("新标题");

        for (Runnable denied : List.<Runnable>of(
                () -> drafts.get(asVerified(provider), first.id()),
                () -> drafts.update(asVerified(provider), first.id(), cleared),
                () -> drafts.delete(asVerified(provider), first.id()),
                () -> drafts.publish(asVerified(provider), first.id(), form()))) {
            assertThatThrownBy(denied::run).isInstanceOfSatisfying(BusinessException.class,
                    ex -> assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.TASK_NOT_FOUND));
        }
        drafts.delete(asVerified(owner), second.id());
        assertThat(count("SELECT COUNT(*) FROM tasks WHERE requester_id=?", owner)).isZero();
        assertThat(count("SELECT COUNT(*) FROM payment_orders WHERE payer_id=?", owner)).isZero();
        var task = drafts.publish(asVerified(owner), first.id(), form());
        assertThat(task.title()).isEqualTo(form().title());
        assertThat(task.status()).isEqualTo(TaskStatus.OPEN);
        assertThat(order(task.id())).isEqualTo("FROZEN");
        assertThat(drafts.list(asVerified(owner))).isEmpty();
    }

    @Test
    void publishingTheSameDraftConcurrentlyCreatesOneTask() throws Exception {
        long draft = drafts.create(asVerified(owner), draftForm()).id();
        race(() -> drafts.publish(asVerified(owner), draft, form()),
                () -> drafts.publish(asVerified(owner), draft, form()));
        assertThat(count("SELECT COUNT(*) FROM tasks WHERE requester_id=?", owner)).isOne();
        assertThat(count("SELECT COUNT(*) FROM payment_orders WHERE payer_id=?", owner)).isOne();
        assertThat(drafts.list(asVerified(owner))).isEmpty();
    }

    @Test
    void reviewDecisionsAndWithdrawalKeepOneEscrowOrderPerTask() {
        long admin = user(false, true);
        long draft = drafts.create(asVerified(owner), draftForm()).id();
        assertThatThrownBy(() -> drafts.publish(asVerified(owner), draft,
                form("13900001111", MatchingMode.DIRECT_ACCEPT)))
                .isInstanceOfSatisfying(BusinessException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.CONTENT_BLOCKED));
        assertThat(drafts.get(asVerified(owner), draft)).isNotNull();
        var pending = form("签到", MatchingMode.DIRECT_ACCEPT);
        long approval = drafts.publish(asVerified(owner), draft, pending).id();
        assertThat(drafts.list(asVerified(owner))).isEmpty();
        assertThat(order(approval)).isEqualTo("FROZEN");
        tickets.decide(pendingTicket(approval), admin, true, null);
        assertThat(state(approval)).isEqualTo("OPEN");
        assertThat(order(approval)).isEqualTo("FROZEN");

        long rejection = tasks.createTask(asVerified(owner), pending).id();
        tickets.decide(pendingTicket(rejection), admin, false, "超出服务范围");
        assertThat(state(rejection)).isEqualTo("REJECTED");
        assertThat(order(rejection)).isEqualTo("REFUNDED");
        assertThat(count("SELECT COUNT(*) FROM payment_orders WHERE biz_id=?", rejection)).isOne();

        long withdrawal = tasks.createTask(asVerified(owner), pending).id();
        tasks.cancelTask(owner, withdrawal);
        assertThat(ticketState(withdrawal)).isEqualTo("CANCELLED");
        assertThat(order(withdrawal)).isEqualTo("REFUNDED");
    }

    @Test
    void fundsAndVerificationFailuresLeaveNoPublishedTask() {
        long unverified = user(false, false);
        assertThatThrownBy(() -> drafts.create(asCaller(unverified, UserRole.USER, false), draftForm()))
                .isInstanceOfSatisfying(BusinessException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.VERIFICATION_REQUIRED));
        long draft = drafts.create(asVerified(owner), draftForm()).id();
        jdbc.update("UPDATE point_accounts SET balance=0 WHERE user_id=?", owner);
        assertThatThrownBy(() -> drafts.publish(asVerified(owner), draft, form()))
                .isInstanceOf(BusinessException.class);
        assertThat(drafts.get(asVerified(owner), draft)).isNotNull();
        assertThat(count("SELECT COUNT(*) FROM tasks WHERE requester_id=?", owner)).isZero();
        assertThat(count("SELECT COUNT(*) FROM payment_orders WHERE payer_id=?", owner)).isZero();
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
            tasks.cancelTask(owner, id);
        }
        assertCancelledApplication(provider, original.getId(), TaskStatus.CANCELLED);
        assertThat(tasks.getTaskDetail(id, provider).routeHint()).isNull();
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
        long proofId = completion.submitCompletionProof(provider, id, new SubmitCompletionRequest("已完成")).getId();
        jdbc.update("DELETE FROM user_credits WHERE user_id=?", provider);
        assertThatThrownBy(() -> completion.confirmCompletion(owner, id, fid, proofId))
                .isInstanceOf(BusinessException.class);
        assertThat(state(id)).isEqualTo("IN_PROGRESS");
        assertThat(text("SELECT status FROM task_fulfillments WHERE id=?", fid)).isEqualTo("PENDING_CONFIRMATION");
        assertThat(order(id)).isEqualTo("FROZEN");
        assertThat(count("SELECT balance FROM point_accounts WHERE user_id=?", provider)).isEqualTo(100);
        assertThat(eventCount(fid, "COMPLETION_CONFIRMED")).isZero();
        jdbc.update("INSERT INTO user_credits(user_id) VALUES(?)", provider);
        completion.confirmCompletion(owner, id, fid, proofId);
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
        assertThatThrownBy(() -> tasks.cancelTask(owner, id)).isInstanceOf(BusinessException.class);
        reports.punish(id, owner, "下架");
        assertThat(state(id)).isEqualTo("IN_PROGRESS");
        var first = completion.submitCompletionProof(winner, id, new SubmitCompletionRequest("第一份交付"));
        completion.rejectCompletion(owner, id, first.getFulfillmentId(), first.getId(), "缺少第二页");
        var second = completion.submitCompletionProof(winner, id, new SubmitCompletionRequest("第二份交付"));
        assertThat(first.getFulfillmentId()).isEqualTo(second.getFulfillmentId());
        assertThat(text("SELECT reject_reason FROM completion_proofs WHERE id=?", first.getId())).isEqualTo("缺少第二页");
        long fid = second.getFulfillmentId();
        assertThatThrownBy(() -> completion.confirmCompletion(owner, id, fid, first.getId()))
                .isInstanceOfSatisfying(BusinessException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.TASK_STATE_CONFLICT));
        assertThatThrownBy(() -> completion.rejectCompletion(owner, id, fid, first.getId(), "旧页面退回"))
                .isInstanceOfSatisfying(BusinessException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.TASK_STATE_CONFLICT));
        assertThatThrownBy(() -> completion.confirmCompletion(owner, id, fid + 1, second.getId()))
                .isInstanceOfSatisfying(BusinessException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.TASK_STATE_CONFLICT));
        assertThatThrownBy(() -> completion.confirmCompletion(winner, id, fid, second.getId()))
                .isInstanceOfSatisfying(BusinessException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.ACCESS_DENIED));
        assertThat(order(id)).isEqualTo("FROZEN");
        var page = new PageQuery();
        assertThat(ledger.frozenTasks(owner, page).items()).singleElement().satisfies(row -> {
            assertThat(row.taskId()).isEqualTo(id);
            assertThat(row.amount()).isEqualTo(12);
        });
        assertThat(ledger.frozenTasks(winner, page).total()).isZero();
        assertThat(eventCount(fid, "COMPLETION_CONFIRMED")).isZero();
        assertThat(eventCount(fid, "COMPLETION_REJECTED")).isOne();
        assertThat(count("SELECT COUNT(*) FROM completion_proofs WHERE id=? AND rejected_at IS NULL",
                second.getId())).isOne();
        race(() -> completion.confirmCompletion(owner, id, fid, second.getId()),
                () -> completion.confirmCompletion(owner, id, fid, second.getId()));
        assertThat(state(id)).isEqualTo("COMPLETED");
        assertThat(order(id)).isEqualTo("SETTLED");
        assertThat(ledger.frozenTasks(owner, page).total()).isZero();
        assertThat(ledger.creditHistory(owner, page).items()).anySatisfy(row -> {
            assertThat(row.fulfillmentId()).isEqualTo(fid);
            assertThat(row.changeValue()).isEqualTo(2);
        });
        assertThat(count("SELECT balance FROM point_accounts WHERE user_id=?", winner)).isEqualTo(112);
        assertThat(count("SELECT COUNT(*) FROM credit_records WHERE source_type='FULFILLMENT' AND source_id=?",
                first.getFulfillmentId())).isEqualTo(2);
    }

    @Test
    void overviewCountsTasksBeforePagingAndChangesWithWithdrawalsAndDeadline() {
        long id = tasks.createTask(asVerified(owner), form("帮忙取书", MatchingMode.APPLICATION)).id();
        long other = user(true, false);
        var msg = new CreateTaskApplicationRequest("可以帮忙");
        var first = matching.createApplication(asVerified(provider), id, msg);
        var second = matching.createApplication(asVerified(other), id, msg);
        PageQuery page = new PageQuery();
        page.setSize(1);
        var pending = TaskOverviewSection.PENDING;
        var recent = TaskOverviewSection.RECENT;
        assertThat(tasks.pendingCount(owner)).isOne();
        assertThat(tasks.overview(owner, pending, page).items()).singleElement().satisfies(item -> {
            assertThat(item.taskId()).isEqualTo(id);
            assertThat(item.candidateCount()).isEqualTo(2);
            assertThat(item.nextAction()).isEqualTo(TaskNextAction.SELECT_PROVIDER);
            assertThat(item.dueAt()).isEqualTo(item.deadline());
        });
        assertThat(tasks.overview(provider, recent, page).items()).singleElement()
                .satisfies(item -> assertThat(item.myRole()).isEqualTo(TaskOverviewRole.APPLICANT));
        assertThat(tasks.pendingCount(provider)).isZero();
        long another = tasks.createTask(asVerified(other), form()).id();
        matching.acceptDirect(asVerified(owner), another);
        assertThat(tasks.pendingCount(owner)).isEqualTo(2);
        var result = tasks.overview(owner, pending, page);
        assertThat(result.total()).isEqualTo(2);
        assertThat(result.items().get(0).taskId()).isEqualTo(id);
        page.setPage(2);
        assertThat(tasks.overview(owner, pending, page).items().get(0).taskId()).isEqualTo(another);
        page.setPage(1);
        matching.withdrawApplication(other, second.getId());
        assertThat(tasks.overview(owner, pending, page).items().get(0).candidateCount()).isOne();
        matching.withdrawApplication(provider, first.getId());
        assertThat(tasks.pendingCount(owner)).isOne();
        matching.createApplication(asVerified(provider), id, msg);
        expire(id);
        assertThat(tasks.pendingCount(owner)).isOne();
        assertThat(tasks.overview(owner, recent, page).items().get(0).candidateCount()).isZero();
    }

    @Test
    void overviewFollowsTheCurrentDeliveryAcrossRolesAndReminders() {
        long id = tasks.createTask(asVerified(owner), form()).id();
        long fid = matching.acceptDirect(asVerified(provider), id).getId();
        var pending = TaskOverviewSection.PENDING;
        var recent = TaskOverviewSection.RECENT;
        PageQuery page = new PageQuery();
        assertThat(tasks.overview(provider, pending, page).items()).singleElement().satisfies(item -> {
            assertThat(item.nextAction()).isEqualTo(TaskNextAction.SUBMIT);
            assertThat(item.fulfillmentId()).isEqualTo(fid);
            assertThat(item.rewardType()).isEqualTo(RewardType.ONLINE);
            assertThat(item.dueAt()).isNotNull().isEqualTo(item.deliveryDeadline());
        });
        assertThat(tasks.overview(owner, TaskOverviewSection.ACTIVE, page).total()).isOne();
        assertThat(tasks.overview(provider, TaskOverviewSection.ACTIVE, page).total()).isZero();
        assertThat(tasks.overview(owner, TaskOverviewSection.ENDED, page).total()).isZero();
        assertThat(tasks.overview(owner, recent, page).items().get(0).peerId()).isEqualTo(provider);
        var proof = new SubmitCompletionRequest("已提交");
        long first = completion.submitCompletionProof(provider, id, proof).getId();
        assertThat(tasks.pendingCount(provider)).isZero();
        assertThat(tasks.overview(owner, pending, page).items().get(0).dueAt()).isNull();
        ageSubmission(fid);
        timeouts.processTimeouts(LocalDateTime.now());
        assertThat(tasks.overview(owner, pending, page).items()).singleElement().satisfies(item -> {
            assertThat(item.nextAction()).isEqualTo(TaskNextAction.CONFIRM);
            assertThat(item.dueAt()).isEqualTo(item.confirmationTimeoutRemindedAt().plusHours(24));
        });
        completion.rejectCompletion(owner, id, fid, first, "请补交");
        assertThat(tasks.pendingCount(owner)).isZero();
        assertThat(tasks.overview(provider, pending, page).items().get(0).nextAction())
                .isEqualTo(TaskNextAction.RESUBMIT);
        long second = completion.submitCompletionProof(provider, id, proof).getId();
        assertThat(tasks.overview(owner, pending, page).items().get(0).dueAt()).isNull();
        completion.confirmCompletion(owner, id, fid, second);
        assertThat(tasks.pendingCount(owner)).isZero();
        assertThat(tasks.overview(owner, TaskOverviewSection.ACTIVE, page).total()).isZero();
        assertThat(tasks.overview(owner, TaskOverviewSection.ENDED, page).total()).isOne();
        assertThat(tasks.overview(provider, TaskOverviewSection.ENDED, page).total()).isOne();
        assertThat(tasks.overview(owner, recent, page).items().get(0).fulfillmentStatus())
                .isEqualTo(FulfillmentStatus.COMPLETED);
        assertThat(tasks.overview(user(true, false), recent, page).items()).isEmpty();
    }

    @Test
    void simultaneousCandidateSelectionRejectsOthersAndAllowsReapplicationAfterRelease() throws Exception {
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
        long fid = count("SELECT current_fulfillment_id FROM tasks WHERE id=?", id);
        agreeRelease(id, fid, winner);
        assertThat(fulfillmentReads.detail(fid, winner).routeHint()).isNull();
        assertThat(count("SELECT COUNT(*) FROM tasks WHERE id=? AND current_fulfillment_id IS NULL", id)).isOne();
        assertThat(matching.createApplication(asVerified(provider), id, msg).getId()).isEqualTo(a.getId());
        assertThat(matching.createApplication(asVerified(other), id, msg).getId()).isEqualTo(b.getId());
        assertThat(count("SELECT COUNT(*) FROM task_applications WHERE task_id=? AND status='PENDING'", id))
                .isEqualTo(2);
        matching.withdrawApplication(other, b.getId());
        assertThat(text("SELECT status FROM task_applications WHERE id=?", b.getId())).isEqualTo("WITHDRAWN");
    }

    @ParameterizedTest
    @CsvSource({"3,false,OPEN,FROZEN,0", "10,false,OPEN,FROZEN,0", "10,true,CANCELLED,REFUNDED,0"})
    void agreedReleaseRefundsOnlyAfterRecruitmentDeadline(int minutes, boolean expired, String taskState,
                                                               String paymentState, int delta) {
        long id = tasks.createTask(asVerified(owner), form()).id();
        var row = matching.acceptDirect(asVerified(provider), id);
        jdbc.update("UPDATE task_fulfillments SET accepted_at=DATE_SUB(NOW(),INTERVAL ? MINUTE) WHERE id=?",
                minutes, row.getId());
        if (expired) {
            expire(id);
        }
        agreeRelease(id, row.getId(), provider);
        assertThat(state(id)).isEqualTo(taskState);
        assertThat(order(id)).isEqualTo(paymentState);
        assertThat(text("SELECT status FROM task_fulfillments WHERE id=?", row.getId())).isEqualTo("WITHDRAWN");
        assertThat(credit(provider)).isEqualTo(delta);
    }

    @ParameterizedTest
    @CsvSource({"NO_FAULT_RELEASE,WITHDRAWN,OPEN,FROZEN,0,0",
            "FAVOR_PROVIDER,COMPLETED,COMPLETED,SETTLED,2,4",
            "PROVIDER_BREACH,TERMINATED,TERMINATED,REFUNDED,0,-15",
            "REQUESTER_BREACH_SETTLED,COMPLETED,COMPLETED,SETTLED,-15,4",
            "REQUESTER_BREACH_REFUNDED,TERMINATED,TERMINATED,REFUNDED,-15,0"})
    void disputeSuspendsClockAndResolvesOnlyOnce(DisputeRuling ruling, String end, String taskState,
                                                 String paymentState, int requesterCredit, int providerCredit)
            throws Exception {
        long admin = user(false, true);
        long id = tasks.createTask(asVerified(owner), form()).id();
        long fid = matching.acceptDirect(asVerified(provider), id).getId();
        completion.submitCompletionProof(provider, id, new SubmitCompletionRequest("已交付"));
        ageSubmission(fid);
        timeouts.processTimeouts(LocalDateTime.now());
        assertThat(confirmationReminder(fid)).isNotNull();
        long d = disputes.open(owner, id, "交付不符", List.of()).getId();
        assertThat(tasks.pendingCount(owner)).isZero();
        assertThat(tasks.pendingCount(provider)).isZero();
        assertThat(confirmationReminder(fid)).isNull();
        assertThatThrownBy(() -> disputes.open(provider, id, "重复", List.of())).isInstanceOf(BusinessException.class);
        disputes.supplement(provider, d, "接收记录", List.of());
        disputes.supplement(owner, d, "交付记录", List.of());
        assertThat(eventCount(fid, "DISPUTE_EVIDENCE_ADDED")).isEqualTo(2);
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
        await().atMost(Duration.ofSeconds(5)).untilAsserted(() ->
                assertThat(count("SELECT COUNT(*) FROM notifications WHERE related_type='TASK' AND related_id=?"
                        + " AND type='OPEN_TIMEOUT_REMINDER'", id)).isOne());
        assertThat(text("SELECT open_timeout_reminded_at FROM tasks WHERE id=?", id)).isNotNull();
        assertThat(state(id)).isEqualTo("OPEN");
        jdbc.update("UPDATE tasks SET open_timeout_reminded_at=NOW()-INTERVAL 25 HOUR WHERE id=?", id);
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
        long proofId = completion.submitCompletionProof(provider, id, proof).getId();
        ageSubmission(fid);
        timeouts.processTimeouts(LocalDateTime.now());
        assertThat(confirmationReminder(fid)).isNotNull();
        ageConfirmationReminder(fid);
        completion.rejectCompletion(owner, id, fid, proofId, "请补充");
        assertThat(confirmationReminder(fid)).isNull();
        completion.submitCompletionProof(provider, id, proof);
        timeouts.processTimeouts(LocalDateTime.now());
        assertThat(confirmationReminder(fid)).isNull();
        ageSubmission(fid);
        timeouts.processTimeouts(LocalDateTime.now());
        assertThat(confirmationReminder(fid)).isNotNull();
        assertThat(order(id)).isEqualTo("FROZEN");
        ageConfirmationReminder(fid);
        timeouts.processTimeouts(LocalDateTime.now());
        assertThat(state(id)).isEqualTo("COMPLETED");
        assertThat(order(id)).isEqualTo("SETTLED");
        assertThat(histories.selectForFulfillment(fid)).extracting(FulfillmentHistory::getToStatus)
                .containsExactly(FulfillmentStatus.IN_PROGRESS, FulfillmentStatus.PENDING_CONFIRMATION,
                        FulfillmentStatus.IN_PROGRESS, FulfillmentStatus.PENDING_CONFIRMATION,
                        FulfillmentStatus.COMPLETED);
    }

    private void agreeRelease(long id, long fid, long partner) {
        var request = negotiations.propose(partner, id, fid,
                new ProposeNegotiationRequest(NegotiationKind.RELEASE, "无法继续", null));
        assertThat(state(id)).isEqualTo("IN_PROGRESS");
        var accept = new HandleNegotiationRequest(NegotiationAction.ACCEPT, null);
        assertThatThrownBy(() -> negotiations.handle(partner, id, fid, request.id(), accept))
                .isInstanceOf(BusinessException.class);
        negotiations.handle(owner, id, fid, request.id(), accept);
        assertThatThrownBy(() -> negotiations.handle(owner, id, fid, request.id(), accept))
                .isInstanceOf(BusinessException.class);
    }

    @Test
    void extensionKeepsTheOriginalLimitAndDoesNotLeakToTheNextProvider() {
        var task = tasks.createTask(asVerified(owner), form());
        long id = task.id();
        var first = matching.acceptDirect(asVerified(provider), id);
        long fid = first.getId();
        var limit = task.createdAt().plusDays(30);
        var form = new ProposeNegotiationRequest(NegotiationKind.EXTEND, "  需要改期 ", limit);
        var request = negotiations.propose(owner, id, fid, form);
        assertThat(request.reason()).isEqualTo("需要改期");
        assertThat(tasks.pendingCount(provider)).isOne();
        assertThat(tasks.overview(provider, TaskOverviewSection.PENDING, new PageQuery()).items())
                .singleElement().satisfies(item -> {
                    assertThat(item.nextAction()).isEqualTo(TaskNextAction.RESPOND);
                    assertThat(item.deliveryDeadline()).isEqualTo(task.deliveryDeadline());
                    assertThat(item.dueAt()).isEqualTo(request.expiresAt());
                });
        var accept = new HandleNegotiationRequest(NegotiationAction.ACCEPT, null);
        negotiations.handle(provider, id, fid, request.id(), accept);
        assertThat(fulfillmentReads.detail(fid, provider).fulfillment().deliveryDeadline()).isEqualTo(limit);
        assertThatThrownBy(() -> negotiations.propose(provider, id, fid,
                new ProposeNegotiationRequest(NegotiationKind.EXTEND, "再延一天", limit.plusSeconds(1))))
                .isInstanceOf(BusinessException.class);
        agreeRelease(id, fid, provider);
        long next = user(true, false);
        var second = matching.acceptDirect(asVerified(next), id);
        assertThat(second.getDeliveryDeadline()).isEqualTo(task.deliveryDeadline());
        assertThat(fulfillmentReads.detail(second.getId(), next).negotiations()).isEmpty();
        assertThatThrownBy(() -> fulfillmentReads.detail(fid, next)).isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> negotiations.handle(next, id, fid, request.id(), accept))
                .isInstanceOf(BusinessException.class);
    }

    @Test
    void expiredRequestsLeaveTheOverviewImmediatelyAndCannotBlockNewRequests() {
        var task = tasks.createTask(asVerified(owner), form());
        long id = task.id();
        long fid = matching.acceptDirect(asVerified(provider), id).getId();
        var release = new ProposeNegotiationRequest(NegotiationKind.RELEASE, "没有时间", null);
        var first = negotiations.propose(provider, id, fid, release);
        assertThat(tasks.pendingCount(owner)).isOne();
        jdbc.update("UPDATE fulfillment_negotiations SET expires_at=NOW() WHERE id=?", first.id());
        assertThat(tasks.pendingCount(owner)).isZero();
        var accept = new HandleNegotiationRequest(NegotiationAction.ACCEPT, null);
        assertThatThrownBy(() -> negotiations.handle(owner, id, fid, first.id(), accept))
                .isInstanceOf(BusinessException.class);
        assertThat(fulfillmentReads.detail(fid, owner).negotiations().get(0).status())
                .isEqualTo(NegotiationStatus.EXPIRED);
        var second = negotiations.propose(provider, id, fid, release);
        var reject = new HandleNegotiationRequest(NegotiationAction.REJECT, " 已交接 ");
        assertThat(negotiations.handle(owner, id, fid, second.id(), reject).rejectionReason()).isEqualTo("已交接");
        var third = negotiations.propose(owner, id, fid, release);
        negotiations.handle(owner, id, fid, third.id(), new HandleNegotiationRequest(NegotiationAction.WITHDRAW, null));
        assertThat(eventCount(fid, "NEGOTIATION_EXPIRED")).isOne();
        assertThat(state(id)).isEqualTo("IN_PROGRESS");
    }

    @Test
    void submissionInvalidatesNegotiationAndOnlyTwoReturnsAreAllowed() {
        var task = tasks.createTask(asVerified(owner), form());
        long id = task.id();
        long fid = matching.acceptDirect(asVerified(provider), id).getId();
        var release = new ProposeNegotiationRequest(NegotiationKind.RELEASE, "临时有事", null);
        negotiations.propose(provider, id, fid, release);
        jdbc.update("UPDATE task_fulfillments SET delivery_deadline=NOW()-INTERVAL 1 HOUR WHERE id=?", fid);
        var proof = new SubmitCompletionRequest("已提交");
        var first = completion.submitCompletionProof(provider, id, proof);
        assertThat(first.getDeliveryDeadline()).isBefore(first.getSubmittedAt());
        completion.rejectCompletion(owner, id, fid, first.getId(), "请补图");
        var detail = fulfillmentReads.detail(fid, provider);
        assertThat(detail.negotiations().get(0).expiryReason()).isEqualTo(NegotiationExpiry.SUBMITTED);
        assertThat(detail.fulfillment().deliveryDeadline())
                .isEqualTo(detail.submissions().get(0).proof().rejectedAt().plusHours(24));
        long second = completion.submitCompletionProof(provider, id, proof).getId();
        completion.rejectCompletion(owner, id, fid, second, "请补说明");
        long third = completion.submitCompletionProof(provider, id, proof).getId();
        assertThatThrownBy(() -> completion.rejectCompletion(owner, id, fid, third, "再补充"))
                .isInstanceOf(BusinessException.class);
        completion.confirmCompletion(owner, id, fid, third);
        assertThat(order(id)).isEqualTo("SETTLED");
    }

    @Test
    void concurrentProposalsAndReleaseVersusSubmissionHaveOnlyOneWinner() throws Exception {
        var task = tasks.createTask(asVerified(owner), form());
        long id = task.id();
        long fid = matching.acceptDirect(asVerified(provider), id).getId();
        var release = new ProposeNegotiationRequest(NegotiationKind.RELEASE, "无法交接", null);
        race(() -> negotiations.propose(owner, id, fid, release),
                () -> negotiations.propose(provider, id, fid, release));
        var pending = fulfillmentReads.detail(fid, owner).negotiations().get(0);
        long responder = pending.initiatorId() == owner ? provider : owner;
        var agree = new HandleNegotiationRequest(NegotiationAction.ACCEPT, null);
        race(() -> negotiations.handle(responder, id, fid, pending.id(), agree),
                () -> completion.submitCompletionProof(provider, id, new SubmitCompletionRequest("完成")));
        var detail = fulfillmentReads.detail(fid, provider);
        var result = detail.negotiations().get(0).status();
        assertThat(result).isEqualTo(detail.submissions().isEmpty()
                ? NegotiationStatus.ACCEPTED : NegotiationStatus.EXPIRED);
        assertThat(order(id)).isEqualTo("FROZEN");
    }

    @Test
    void deliveryRemindersAreOncePerRoundAndTimeoutRefundsOnce() {
        var task = tasks.createTask(asVerified(owner), form());
        long id = task.id();
        var now = LocalDateTime.now().withNano(0);
        jdbc.update("UPDATE tasks SET deadline=?,delivery_deadline=? WHERE id=?",
                now.plusMinutes(10), now.plusMinutes(20), id);
        long fid = matching.acceptDirect(asVerified(provider), id).getId();
        timeouts.processTimeouts(now);
        jdbc.update("UPDATE task_fulfillments SET delivery_deadline=? WHERE id=?", now.minusSeconds(1), fid);
        timeouts.processTimeouts(now);
        timeouts.processTimeouts(now);
        jdbc.update("UPDATE task_fulfillments SET delivery_deadline=? WHERE id=?", now.minusDays(6), fid);
        timeouts.processTimeouts(now);
        timeouts.processTimeouts(now);
        assertThat(order(id)).isEqualTo("FROZEN");
        negotiations.propose(owner, id, fid, new ProposeNegotiationRequest(NegotiationKind.RELEASE, "取消", null));
        jdbc.update("UPDATE task_fulfillments SET delivery_deadline=? WHERE id=?", now.minusDays(7), fid);
        timeouts.processTimeouts(now);
        timeouts.processTimeouts(now);
        assertThat(order(id)).isEqualTo("REFUNDED");
        assertThat(state(id)).isEqualTo("CANCELLED");
        assertThat(eventCount(fid, "DELIVERY_TIMEOUT_CANCELLED")).isOne();
        assertThat(credit(provider)).isZero();
        assertThat(credit(owner)).isZero();
        var detail = fulfillmentReads.detail(fid, provider);
        assertThat(detail.fulfillment().status()).isEqualTo(FulfillmentStatus.TERMINATED);
        assertThat(detail.negotiations().get(0).expiryReason()).isEqualTo(NegotiationExpiry.CANCELLED);
        await().atMost(Duration.ofSeconds(5)).untilAsserted(() -> {
            String sql = "SELECT COUNT(*) FROM notifications WHERE related_type='FULFILLMENT'"
                    + " AND related_id=? AND type=?";
            assertThat(count(sql, fid, "DELIVERY_REMINDER")).isOne();
            assertThat(count(sql, fid, "DELIVERY_OVERDUE")).isEqualTo(2);
            assertThat(count(sql, fid, "DELIVERY_CANCELLATION_REMINDER")).isEqualTo(2);
            assertThat(count(sql, fid, "DELIVERY_TIMEOUT_CANCELLED")).isEqualTo(2);
            assertThat(count(sql + " AND negotiation_id=?", fid, "NEGOTIATION_REQUESTED",
                    detail.negotiations().get(0).id())).isOne();
        });
    }

    @Test
    void delayedScanCannotAllowActionsAfterTheCancellationDeadline() {
        var task = tasks.createTask(asVerified(owner), form());
        long id = task.id();
        long fid = matching.acceptDirect(asVerified(provider), id).getId();
        var form = new ProposeNegotiationRequest(NegotiationKind.EXTEND, "改期", task.createdAt().plusDays(6));
        var request = negotiations.propose(provider, id, fid, form);
        jdbc.update("UPDATE task_fulfillments SET delivery_deadline=NOW()-INTERVAL 7 DAY WHERE id=?", fid);
        assertThat(tasks.pendingCount(owner)).isZero();
        assertThat(tasks.pendingCount(provider)).isZero();
        var accept = new HandleNegotiationRequest(NegotiationAction.ACCEPT, null);
        assertThatThrownBy(() -> negotiations.handle(owner, id, fid, request.id(), accept))
                .isInstanceOf(BusinessException.class).hasMessageContaining("逾期");
        assertThatThrownBy(() -> completion.submitCompletionProof(provider, id, new SubmitCompletionRequest("补交")))
                .isInstanceOf(BusinessException.class).hasMessageContaining("逾期");
        assertThatThrownBy(() -> disputes.open(owner, id, "超时", List.of()))
                .isInstanceOf(BusinessException.class).hasMessageContaining("逾期");
        timeouts.processTimeouts(LocalDateTime.now());
        assertThat(state(id)).isEqualTo("CANCELLED");
        assertThat(order(id)).isEqualTo("REFUNDED");
    }

    @Test
    void disputeInvalidatesPendingApplicationAndSuspendsCancellationUntilRuling() {
        var task = tasks.createTask(asVerified(owner), form());
        long id = task.id();
        long fid = matching.acceptDirect(asVerified(provider), id).getId();
        negotiations.propose(provider, id, fid, new ProposeNegotiationRequest(NegotiationKind.RELEASE, "改期", null));
        var dispute = disputes.open(owner, id, "无法继续", List.of());
        expire(id);
        jdbc.update("UPDATE task_fulfillments SET delivery_deadline=NOW()-INTERVAL 8 DAY WHERE id=?", fid);
        timeouts.processTimeouts(LocalDateTime.now());
        assertThat(order(id)).isEqualTo("FROZEN");
        var detail = fulfillmentReads.detail(fid, owner);
        assertThat(detail.negotiations().get(0).expiryReason()).isEqualTo(NegotiationExpiry.DISPUTED);
        long admin = user(false, true);
        disputes.claim(admin, dispute.getId());
        disputes.resolve(admin, dispute.getId(), DisputeRuling.NO_FAULT_RELEASE, "双方均无过错");
        assertThat(order(id)).isEqualTo("REFUNDED");
        assertThat(state(id)).isEqualTo("CANCELLED");
        assertThat(credit(owner)).isZero();
        assertThat(credit(provider)).isZero();
    }

    @Test
    void invalidDeliveryDeadlinesCannotFreezeFunds() {
        var recruitment = LocalDateTime.now().plusDays(1);
        for (var deadline : List.of(recruitment, recruitment.minusMinutes(1), recruitment.plusDays(30))) {
            var request = new CreateTaskRequest(TaskCategory.ERRAND, null, "取书", "图书馆取书", "东校区", "一楼",
                    null, recruitment, deadline, RewardType.ONLINE, null, "送到服务台", false, null, 12);
            assertThatThrownBy(() -> tasks.createTask(asVerified(owner), request))
                    .isInstanceOfSatisfying(BusinessException.class,
                            ex -> assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.VALIDATION_FAILED));
        }
        assertThat(count("SELECT COUNT(*) FROM payment_orders WHERE payer_id=?", owner)).isZero();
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

    private void ageConfirmationReminder(long id) {
        jdbc.update("UPDATE task_fulfillments SET confirmation_timeout_reminded_at=NOW()-INTERVAL 25 HOUR WHERE id=?",
                id);
    }

    private String confirmationReminder(long id) {
        return text("SELECT confirmation_timeout_reminded_at FROM task_fulfillments WHERE id=?", id);
    }

    private long eventCount(long id, String event) {
        return count("SELECT COUNT(*) FROM fulfillment_histories WHERE fulfillment_id=? AND event_type=?", id, event);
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
        return new SaveTaskDraftRequest(null, null, null, null, null, null, null, null, null, RewardType.ONLINE,
                null, null, null, null, null);
    }

    private CreateTaskRequest form() {
        return form("帮忙取书", MatchingMode.DIRECT_ACCEPT);
    }

    private CreateTaskRequest form(String title, MatchingMode mode) {
        return new CreateTaskRequest(TaskCategory.ERRAND, mode, title, "从图书馆取书", "东校区", "图书馆",
                null, LocalDateTime.now().plusDays(2), LocalDateTime.now().plusDays(3),
                RewardType.ONLINE, null, "送到服务台", false,
                "到门口领取", 12);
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
