package com.campusbridge.integration;

import com.campusbridge.account.enums.UserRole;
import com.campusbridge.account.service.AccountAdminService;
import com.campusbridge.common.enums.Campus;
import com.campusbridge.common.error.BusinessException;
import com.campusbridge.common.error.ErrorCode;
import com.campusbridge.common.page.PageQuery;
import com.campusbridge.discovery.service.TaskDiscoveryService;
import com.campusbridge.discovery.service.UserDiscoveryService;
import com.campusbridge.governance.service.ReviewTicketService;
import com.campusbridge.payment.enums.EscrowStatus;
import com.campusbridge.payment.mapper.PointAccountMapper;
import com.campusbridge.payment.service.PointService;
import com.campusbridge.review.dto.request.CreateReviewRequest;
import com.campusbridge.review.service.ReviewService;
import com.campusbridge.task.dto.request.CreateTaskApplicationRequest;
import com.campusbridge.task.dto.request.CreateTaskRequest;
import com.campusbridge.task.dto.request.EditTaskRequest;
import com.campusbridge.task.dto.request.HandleNegotiationRequest;
import com.campusbridge.task.dto.request.ProposeNegotiationRequest;
import com.campusbridge.task.dto.request.SaveTaskDraftRequest;
import com.campusbridge.task.dto.request.SubmitCompletionRequest;
import com.campusbridge.task.enums.ApplicationStatus;
import com.campusbridge.task.enums.DisputeRuling;
import com.campusbridge.task.enums.MatchingMode;
import com.campusbridge.task.enums.NegotiationAction;
import com.campusbridge.task.enums.NegotiationExpiry;
import com.campusbridge.task.enums.NegotiationStatus;
import com.campusbridge.task.enums.RewardType;
import com.campusbridge.task.enums.TaskCategory;
import com.campusbridge.task.enums.TaskEventType;
import com.campusbridge.task.enums.TaskNextAction;
import com.campusbridge.task.enums.TaskStatus;
import com.campusbridge.task.mapper.TaskMapper;
import com.campusbridge.task.service.CompletionService;
import com.campusbridge.task.service.DisputeService;
import com.campusbridge.task.service.NegotiationService;
import com.campusbridge.task.service.TaskApplicationService;
import com.campusbridge.task.service.TaskDraftService;
import com.campusbridge.task.service.TaskReadService;
import com.campusbridge.task.service.TaskService;
import com.campusbridge.task.service.TaskTimeoutService;
import com.campusbridge.task.spi.TaskReportHandler;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mybatis.spring.SqlSessionTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.awaitility.Awaitility.await;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;

@SpringBootTest
@ActiveProfiles("test")
@EnabledIfEnvironmentVariable(named = "CAMPUSBRIDGE_TEST_MYSQL_URL", matches = ".+")
class TaskConsistencyMySqlTest implements TestCaller {
    @Autowired private AccountAdminService accountAdmin;
    @Autowired private PointService points;
    @Autowired private UserDiscoveryService people;
    @MockitoSpyBean private PointAccountMapper pointAccounts;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private TaskService tasks;
    @Autowired private TaskDiscoveryService discovery;
    @Autowired private SqlSessionTemplate sql;
    @MockitoSpyBean private TaskMapper mapper;
    @Autowired private NegotiationService negotiations;
    @Autowired private TaskReadService records;
    @Autowired private ReviewService reviews;
    @Autowired private TaskDraftService drafts;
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
    void balanceAndCalendarUseOneSnapshotWhenCheckInCommitsBetweenReads() {
        int balance = points.account(owner).balance();
        doAnswer(call -> {
            var row = sql.getMapper(PointAccountMapper.class).find(owner);
            CompletableFuture.runAsync(() -> points.checkIn(owner)).get(10, TimeUnit.SECONDS);
            return row;
        }).when(pointAccounts).find(owner);
        var result = points.account(owner);
        assertThat(result.balance()).isEqualTo(balance);
        assertThat(result.checkedInToday()).isFalse();
        assertThat(result.recentCheckInDates()).isEmpty();
        assertThat(count("SELECT balance FROM point_accounts WHERE user_id=?", owner)).isEqualTo(balance + 5);
    }

    @Test
    void homepageUsesOneSnapshotWhenCompletionAndReviewCommitBetweenReads() {
        long id = tasks.createTask(asVerified(owner), form()).id();
        matching.acceptDirect(asVerified(provider), id, 1);
        long proof = completion.submitCompletionProof(provider, id, new SubmitCompletionRequest("已完成")).getId();
        var ids = java.util.Set.of(provider);
        doAnswer(call -> {
            var completed = sql.getMapper(TaskMapper.class).completions(ids);
            CompletableFuture.runAsync(() -> {
                completion.confirmCompletion(owner, id, proof);
                reviews.createReview(owner, id, new CreateReviewRequest(5, "不错"));
            }).get(10, TimeUnit.SECONDS);
            return completed;
        }).when(mapper).completions(ids);
        var summary = people.getUserHomepage(provider, null).reviewSummary();
        assertThat(summary.providerCompletedCount()).isZero();
        assertThat(summary.providerReviewCount()).isZero();
        assertThat(reviews.publicReviews(provider, 1, 10).total()).isOne();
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
            assertThatThrownBy(denied::run).isInstanceOfSatisfying(BusinessException.class,
                    ex -> assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.TASK_NOT_FOUND));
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
            assertThatThrownBy(stale::run).isInstanceOfSatisfying(BusinessException.class,
                    ex -> assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.RESOURCE_CONFLICT));
        }
        var current = drafts.get(asVerified(owner), seen.id());
        assertThat(current.title()).isEqualTo("新版需求");
        assertThat(current.draftVersion()).isEqualTo(saved.draftVersion());
        assertThat(count("SELECT COUNT(*) FROM tasks WHERE requester_id=?", owner)).isZero();
        assertThat(count("SELECT COUNT(*) FROM payment_orders WHERE payer_id=?", owner)).isZero();
    }

    @Test
    void publishingTheSameDraftConcurrentlyCreatesOneTask() throws Exception {
        long draft = drafts.create(asVerified(owner), draftForm()).id();
        race(() -> drafts.publish(asVerified(owner), draft, 1, form()),
                () -> drafts.publish(asVerified(owner), draft, 1, form()));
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
        long open = tasks.createTask(caller, form("取书", mode, contact)).id();
        assertThat(state(open)).isEqualTo("OPEN");
        assertThat(tasks.getTaskDetail(open, provider).routeHint()).isNull();
        long pending = tasks.createTask(caller, form("签到", mode, contact)).id();
        assertThat(state(pending)).isEqualTo("PENDING_REVIEW");
    }

    @Test
    void reviewDecisionsAndWithdrawalKeepOneEscrowOrderPerTask() {
        long admin = user(false, true);
        long draft = drafts.create(asVerified(owner), draftForm()).id();
        assertThatThrownBy(() -> drafts.publish(asVerified(owner), draft, 1,
                form("13900001111", MatchingMode.DIRECT_ACCEPT)))
                .isInstanceOfSatisfying(BusinessException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.CONTENT_BLOCKED));
        assertThat(drafts.get(asVerified(owner), draft)).isNotNull();
        var pending = form("签到", MatchingMode.DIRECT_ACCEPT);
        long approval = drafts.publish(asVerified(owner), draft, 1, pending).id();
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
    void insufficientFundsWithExistingEscrowRejectsTheLargestAmountWithoutChangingBalances() {
        tasks.createTask(asVerified(owner), form());
        var before = points.account(owner);
        var request = new CreateTaskRequest(TaskCategory.ERRAND, null, "取书", "从图书馆取书", Campus.仙林, "一楼",
                null, LocalDateTime.now().plusDays(1), LocalDateTime.now().plusDays(2),
                RewardType.ONLINE, null, "送到服务台", false, null, Integer.MAX_VALUE);
        assertThatThrownBy(() -> tasks.createTask(asVerified(owner), request))
                .isInstanceOfSatisfying(BusinessException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.INSUFFICIENT_POINTS));
        assertThat(points.account(owner)).isEqualTo(before);
        assertThat(count("SELECT COUNT(*) FROM tasks WHERE requester_id=?", owner)).isOne();
        assertThat(count("SELECT COUNT(*) FROM payment_orders WHERE payer_id=?", owner)).isOne();
        assertThat(count("SELECT COUNT(*) FROM point_transactions WHERE user_id=?", owner)).isOne();
    }

    @Test
    void fundsAndVerificationFailuresLeaveNoPublishedTask() {
        long unverified = user(false, false);
        assertThatThrownBy(() -> drafts.create(asCaller(unverified, UserRole.USER, false), draftForm()))
                .isInstanceOfSatisfying(BusinessException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.VERIFICATION_REQUIRED));
        long draft = drafts.create(asVerified(owner), draftForm()).id();
        jdbc.update("UPDATE point_accounts SET balance=0 WHERE user_id=?", owner);
        assertThatThrownBy(() -> drafts.publish(asVerified(owner), draft, 1, form()))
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
                new CreateTaskApplicationRequest(1, "可以协助"));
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
            assertThat(view.task().campus()).isEqualTo(Campus.仙林);
            assertThat(view.task().rewardAmount()).isEqualTo(12);
            assertThat(view.task().routeHint()).isNull();
        });
    }

    private long pendingTicket(long id) {
        return count("SELECT id FROM content_review_tickets WHERE target_id=? AND target_type='TASK'"
                + " AND status='PENDING'", id);
    }

    private EditTaskRequest edit(String title, int version, int amount) {
        return new EditTaskRequest(version, TaskCategory.ERRAND, MatchingMode.APPLICATION, title, "调整地点",
                Campus.仙林, "南门", null, LocalDateTime.now().plusDays(1), LocalDateTime.now().plusDays(2),
                RewardType.ONLINE, null, "送到", false, null, amount);
    }

    private long recruiting() {
        return tasks.createTask(asVerified(owner), form("帮忙取书", MatchingMode.APPLICATION)).id();
    }

    private long apply(long id, long user) {
        return matching.createApplication(asVerified(user), id, new CreateTaskApplicationRequest(1, "可以帮忙")).getId();
    }

    private void denied(Runnable action) {
        assertThatThrownBy(action::run).isInstanceOf(BusinessException.class);
    }

    @Test
    void editPreservesEscrowAndReviewVersionsAndRejectionIsFinal() {
        long admin = user(false, true);
        long id = tasks.createTask(asVerified(owner), form("签到", MatchingMode.APPLICATION)).id();
        long first = pendingTicket(id);
        tickets.decide(first, admin, true, null);
        denied(() -> tasks.edit(asVerified(owner), id, edit("改金额", 1, 30)));
        var edited = tasks.edit(asVerified(owner), id, edit("请核对签到路线", 1, 12));
        assertThat(edited.termsVersion()).isEqualTo(2);
        assertThat(edited.status()).isEqualTo(TaskStatus.PENDING_REVIEW);
        assertThat(edited.routeHint()).isNull();
        assertThat(order(id)).isEqualTo("FROZEN");
        denied(() -> tickets.decide(first, admin, true, null));
        long second = pendingTicket(id);
        assertThat(second).isNotEqualTo(first);
        tickets.decide(second, admin, false, "不符合要求");
        denied(() -> tasks.edit(asVerified(owner), id, edit("再次修改", 2, 12)));
        denied(() -> tasks.cancelTask(owner, id));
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
    void validCandidatesFollowBansAndApplicationsKeepIndependentIds() {
        long id = recruiting();
        long first = apply(id, provider);
        matching.withdrawApplication(provider, first);
        long second = apply(id, provider);
        assertThat(second).isNotEqualTo(first);
        denied(() -> matching.acceptApplication(owner, id, first, 1));
        denied(() -> tasks.edit(asVerified(owner), id, edit("修改", 1, 12)));
        assertThat(tasks.pendingCount(owner)).isOne();
        jdbc.update("UPDATE users SET enabled=0 WHERE id=?", provider);
        assertThat(matching.listApplications(owner, id)).isEmpty();
        assertThat(tasks.pendingCount(owner)).isZero();
        denied(() -> matching.acceptApplication(owner, id, second, 1));
        denied(() -> tasks.edit(asVerified(owner), id, edit("13900001111", 1, 12)));
        jdbc.update("UPDATE users SET disabled_until=NOW() WHERE id=?", provider);
        assertThat(tasks.pendingCount(owner)).isZero();
        assertThat(matching.listApplications(owner, id)).isEmpty();
        denied(() -> matching.acceptApplication(owner, id, second, 1));
        accountAdmin.restoreExpiredAccounts();
        assertThat(tasks.pendingCount(owner)).isOne();
        assertThat(matching.listApplications(owner, id)).singleElement()
                .satisfies(a -> assertThat(a.applicationId()).isEqualTo(second));
        denied(() -> tasks.edit(asVerified(owner), id, edit("修改", 1, 12)));
        jdbc.update("UPDATE users SET enabled=0, disabled_until=NULL WHERE id=?", provider);
        tasks.edit(asVerified(owner), id, edit("签到路线", 1, 12));
        jdbc.update("UPDATE users SET enabled=1 WHERE id=?", provider);
        var rows = matching.listMyApplications(provider);
        assertThat(rows).hasSize(2);
        assertThat(rows.get(0).application().status()).isEqualTo(ApplicationStatus.CANCELLED);
        assertThat(rows.get(0).application().handledAt()).isNotNull();
        assertThat(rows.get(0).task()).isNull();
        tickets.decide(pendingTicket(id), user(false, true), true, null);
        denied(() -> apply(id, provider));
        matching.createApplication(asVerified(provider), id, new CreateTaskApplicationRequest(2, "再次申请"));
        assertThat(tasks.pendingCount(owner)).isOne();
    }

    @Test
    void banOnEitherParticipantBlocksBothMatchingModesButKeepsSelectionPending() {
        long direct = tasks.createTask(asVerified(owner), form()).id();
        long id = recruiting();
        long application = apply(id, provider);
        for (long banned : List.of(owner, provider)) {
            jdbc.update("UPDATE users SET enabled=0 WHERE id=?", banned);
            assertThat(tasks.pendingCount(owner)).isEqualTo(banned == owner ? 1 : 0);
            assertThatThrownBy(() -> matching.acceptDirect(asVerified(provider), direct, 1))
                    .isInstanceOfSatisfying(BusinessException.class,
                            ex -> assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.ACCESS_DENIED));
            var expected = banned == owner ? ErrorCode.ACCESS_DENIED : ErrorCode.TASK_STATE_CONFLICT;
            assertThatThrownBy(() -> matching.acceptApplication(owner, id, application, 1))
                    .isInstanceOfSatisfying(BusinessException.class,
                            ex -> assertThat(ex.getErrorCode()).isEqualTo(expected));
            assertThat(state(id)).isEqualTo("OPEN");
            assertThat(order(direct)).isEqualTo("FROZEN");
            jdbc.update("UPDATE users SET enabled=1 WHERE id=?", banned);
        }
        matching.acceptApplication(owner, id, application, 1);
    }

    @Test
    void taskDetailKeepsTheSnapshotFromBeforeConcurrentRelease() {
        long id = tasks.createTask(asVerified(owner), form()).id();
        matching.acceptDirect(asVerified(provider), id, 1);
        var release = negotiations.propose(provider, id, new ProposeNegotiationRequest("无法继续"));
        var agree = new HandleNegotiationRequest(NegotiationAction.ACCEPT, null);
        doAnswer(call -> {
            var task = sql.getMapper(TaskMapper.class).selectVisibleDetail(id, provider, false);
            CompletableFuture.runAsync(() -> negotiations.handle(owner, id, release.id(), agree))
                    .get(10, TimeUnit.SECONDS);
            return task;
        }).when(mapper).selectVisibleDetail(id, provider, false);

        var detail = discovery.getTaskDetail(id, provider);
        assertThat(detail.item().task().status()).isEqualTo(TaskStatus.IN_PROGRESS);
        assertThat(detail.record().escrowStatus()).isEqualTo(EscrowStatus.FROZEN);
        assertThat(detail.record().negotiations().get(0).status()).isEqualTo(NegotiationStatus.PENDING);
        assertThat(state(id)).isEqualTo("CANCELLED");
        assertThat(order(id)).isEqualTo("REFUNDED");
    }

    @Test
    void pendingPageKeepsTheCountSnapshotWhenLastApplicantWithdraws() {
        long id = recruiting();
        long application = apply(id, provider);
        doAnswer(call -> {
            long total = sql.getMapper(TaskMapper.class).countPending(owner, call.getArgument(1));
            CompletableFuture.runAsync(() -> matching.withdrawApplication(provider, application))
                    .get(10, TimeUnit.SECONDS);
            return total;
        }).when(mapper).countPending(eq(owner), any());

        var page = tasks.pending(owner, new PageQuery());
        assertThat(page.total()).isOne();
        assertThat(page.items()).singleElement().satisfies(item -> {
            assertThat(item.taskId()).isEqualTo(id);
            assertThat(item.candidateCount()).isOne();
        });
        assertThat(matching.listApplications(owner, id)).isEmpty();
    }

    @Test
    void editsRaceWithApplicationsAndDirectAcceptance() throws Exception {
        long id = recruiting();
        race(() -> tasks.edit(asVerified(owner), id, edit("新约定", 1, 12)), () -> apply(id, provider));
        var task = tasks.getTaskDetail(id, owner);
        assertThat(task.candidateCount()).isEqualTo(task.termsVersion() == 1 ? 1 : 0);
        long direct = tasks.createTask(asVerified(owner), form()).id();
        race(() -> tasks.edit(asVerified(owner), direct, edit("新约定", 1, 12)),
                () -> matching.acceptDirect(asVerified(provider), direct, 1));
        var result = tasks.getTaskDetail(direct, owner);
        assertThat(result.status()).isEqualTo(result.termsVersion() == 1 ? TaskStatus.IN_PROGRESS : TaskStatus.OPEN);
    }

    @Test
    void simultaneousDirectAcceptConfirmationAndReviewsHaveOneWinnerEach() throws Exception {
        long rival = user(true, false);
        long id = tasks.createTask(asVerified(owner), form()).id();
        denied(() -> matching.acceptDirect(asVerified(owner), id, 1));
        denied(() -> matching.acceptDirect(asCaller(rival, UserRole.USER, false), id, 1));
        race(() -> matching.acceptDirect(asVerified(provider), id, 1),
                () -> matching.acceptDirect(asVerified(rival), id, 1));
        long winner = count("SELECT provider_id FROM tasks WHERE id=?", id);
        denied(() -> tasks.cancelTask(owner, id));
        denied(() -> completion.submitCompletionProof(owner, id, new SubmitCompletionRequest("越权")));
        long proof = completion.submitCompletionProof(winner, id, new SubmitCompletionRequest("已送到")).getId();
        denied(() -> completion.confirmCompletion(winner, id, proof));
        race(() -> completion.confirmCompletion(owner, id, proof),
                    () -> completion.confirmCompletion(owner, id, proof));
        assertThat(order(id)).isEqualTo("SETTLED");
        assertThat(eventCount(id, "COMPLETION_CONFIRMED")).isOne();
        assertThat(count("SELECT balance FROM point_accounts WHERE user_id=?", winner)).isEqualTo(112);
        var review = new CreateReviewRequest(5, "送达及时");
        race(() -> reviews.createReview(winner, id, review), () -> reviews.createReview(winner, id, review));
        reviews.createReview(owner, id, review);
        assertThat(reviews.listReviews(id, owner)).hasSize(2);
    }

    @Test
    void paymentFailureRollsBackConfirmationAndHistory() {
        long id = tasks.createTask(asVerified(owner), form()).id();
        matching.acceptDirect(asVerified(provider), id, 1);
        long proof = completion.submitCompletionProof(provider, id, new SubmitCompletionRequest("已送到")).getId();
        jdbc.update("UPDATE point_accounts SET frozen_balance=0 WHERE user_id=?", owner);
        assertThatThrownBy(() -> completion.confirmCompletion(owner, id, proof)).isInstanceOf(RuntimeException.class);
        assertThat(state(id)).isEqualTo("PENDING_CONFIRMATION");
        assertThat(order(id)).isEqualTo("FROZEN");
        assertThat(eventCount(id, "COMPLETION_CONFIRMED")).isZero();
        jdbc.update("UPDATE point_accounts SET frozen_balance=12 WHERE user_id=?", owner);
        completion.confirmCompletion(owner, id, proof);
        assertThat(order(id)).isEqualTo("SETTLED");
    }

    @Test
    void selectionCountsTasksBeforePagingAndReleaseNeverReopensRecruitment() throws Exception {
        long id = recruiting();
        long other = user(true, false);
        long first = apply(id, provider);
        long second = apply(id, other);
        var page = new PageQuery();
        page.setSize(1);
        assertThat(tasks.pending(owner, page).items()).singleElement().satisfies(row -> {
            assertThat(row.candidateCount()).isEqualTo(2);
            assertThat(row.nextAction()).isEqualTo(TaskNextAction.SELECT_PROVIDER);
        });
        assertThat(tasks.pendingCount(owner)).isOne();
        race(() -> matching.acceptApplication(owner, id, first, 1),
                () -> matching.acceptApplication(owner, id, second, 1));
        long winner = count("SELECT provider_id FROM tasks WHERE id=?", id);
        assertThat(count("SELECT COUNT(*) FROM task_applications WHERE task_id=? AND status='REJECTED'", id)).isOne();
        var release = negotiations.propose(owner, id, new ProposeNegotiationRequest("无法继续"));
        assertThat(tasks.pending(winner, page).items()).singleElement().satisfies(row -> {
            assertThat(row.nextAction()).isEqualTo(TaskNextAction.RESPOND);
            assertThat(row.negotiationId()).isEqualTo(release.id());
            assertThat(row.deliveryDeadline()).isNotNull();
        });
        negotiations.handle(winner, id, release.id(), new HandleNegotiationRequest(NegotiationAction.ACCEPT, null));
        assertThat(order(id)).isEqualTo("REFUNDED");
        assertThat(state(id)).isEqualTo("CANCELLED");
        assertThat(tasks.getTaskDetail(id, winner).routeHint()).isNull();
        long notSelected = winner == provider ? other : provider;
        assertThat(tasks.getTaskDetail(id, notSelected).cancellationReason()).isNull();
        assertThat(records.visibleRecord(id, notSelected)).isNull();
        await().untilAsserted(() -> {
            assertThat(count("SELECT COUNT(*) FROM notifications WHERE receiver_id=? AND application_id=?"
                    + " AND type='APPLICATION_ACCEPTED'", winner, winner == provider ? first : second)).isOne();
            assertThat(count("SELECT COUNT(*) FROM notifications WHERE receiver_id=? AND negotiation_id=?"
                    + " AND type='NEGOTIATION_ACCEPTED'", owner, release.id())).isOne();
        });
        assertThat(count("SELECT COUNT(*) FROM task_applications WHERE task_id=? AND status='ACCEPTED'", id)).isOne();
        denied(() -> apply(id, other));
        denied(() -> reviews.createReview(owner, id, new CreateReviewRequest(5, null)));
    }

    @ParameterizedTest
    @CsvSource({"NO_FAULT_RELEASE,CANCELLED,0,0", "FAVOR_PROVIDER,COMPLETED,0,0",
            "PROVIDER_BREACH,CANCELLED,0,1", "REQUESTER_BREACH_SETTLED,COMPLETED,1,0",
            "REQUESTER_BREACH_REFUNDED,CANCELLED,1,0"})
    void disputeSuspendsClockAndResolvesOnlyOnce(DisputeRuling ruling, String end, int requester, int worker)
            throws Exception {
        long admin = user(false, true);
        long id = tasks.createTask(asVerified(owner), form()).id();
        matching.acceptDirect(asVerified(provider), id, 1);
        completion.submitCompletionProof(provider, id, new SubmitCompletionRequest("已交付"));
        var opened = disputes.open(owner, id, "交付不符", List.of());
        assertThat(opened.getCreatedAt().getNano()).isZero();
        long d = opened.getId();
        jdbc.update("UPDATE completion_proofs SET submitted_at=NOW()-INTERVAL 3 DAY WHERE task_id=?", id);
        timeouts.processTimeouts(LocalDateTime.now());
        assertThat(state(id)).isEqualTo("DISPUTED");
        assertThat(order(id)).isEqualTo("FROZEN");
        assertThat(tasks.getTaskDetail(id, null).status()).isEqualTo(TaskStatus.IN_PROGRESS);
        disputes.supplement(owner, d, "补充说明", List.of());
        disputes.supplement(provider, d, "补充凭证", List.of());
        assertThat(eventCount(id, "DISPUTE_EVIDENCE_ADDED")).isEqualTo(2);
        denied(() -> disputes.resolve(admin, d, ruling, "未认领", 0));
        denied(() -> disputes.read(asCaller(admin, UserRole.ADMIN, false), d));
        disputes.claim(admin, d);
        var evidence = disputes.read(admin, d);
        assertThat(evidence.history()).isNotEmpty();
        long latest = evidence.latestEvidenceId();
        assertThat(latest).isPositive();
        long other = user(false, true);
        denied(() -> disputes.read(asCaller(other, UserRole.ADMIN, false), d));
        denied(() -> disputes.resolve(other, d, ruling, "其他管理员", latest));
        race(() -> disputes.resolve(admin, d, ruling, "已核对", latest),
                () -> disputes.resolve(admin, d, ruling, "重复裁决", latest));
        assertThat(state(id)).isEqualTo(end);
        var detail = records.readRecord(id, provider);
        var result = detail.dispute();
        assertThat(result.createdAt()).isEqualTo(opened.getCreatedAt()).isBeforeOrEqualTo(result.handledAt());
        assertThat(detail.history()).filteredOn(h -> h.eventType() == TaskEventType.DISPUTE_OPENED)
                .singleElement().satisfies(h -> assertThat(h.createdAt()).isEqualTo(result.createdAt()));
        assertThat(detail.history()).filteredOn(h -> h.eventType() == TaskEventType.DISPUTE_EVIDENCE_ADDED)
                .hasSize(2)
                .allSatisfy(h -> assertThat(h.createdAt()).isBetween(result.createdAt(), result.handledAt()));
        assertThat(detail.history()).filteredOn(h -> h.eventType() == TaskEventType.DISPUTE_RESOLVED)
                .singleElement().satisfies(h -> assertThat(h.createdAt()).isEqualTo(result.handledAt()));
        assertThat(result.taskStatus().name()).isEqualTo(end);
        assertThat(result.ruling()).isEqualTo(ruling);
        assertThat(records.visibleRecord(id, other)).isNull();
        assertThat(order(id)).isEqualTo(end.equals("COMPLETED") ? "SETTLED" : "REFUNDED");
        assertThat(eventCount(id, "DISPUTE_RESOLVED")).isOne();
        assertThat(reviews.publicSummary(owner).requesterBreachCount()).isEqualTo(requester);
        assertThat(reviews.publicSummary(provider).providerBreachCount()).isEqualTo(worker);
        assertThat(reviews.publicSummary(provider).providerCompletedCount()).isEqualTo(end.equals("COMPLETED") ? 1 : 0);
    }

    @Test
    void expiredRecruitmentCancelsEvenIfApprovalOrApplicationArrivesFirst() {
        long id = recruiting();
        expire(id);
        denied(() -> apply(id, provider));
        assertThat(order(id)).isEqualTo("REFUNDED");
        long review = tasks.createTask(asVerified(owner), form("签到", MatchingMode.APPLICATION)).id();
        long ticket = pendingTicket(review);
        expire(review);
        denied(() -> tickets.decide(ticket, user(false, true), true, null));
        assertThat(state(review)).isEqualTo("CANCELLED");
        assertThat(ticketState(review)).isEqualTo("CANCELLED");
        assertThat(order(review)).isEqualTo("REFUNDED");
    }

    @Test
    void resubmissionRestartsConfirmationAndDelayedRemindersDoNotMoveIt() {
        long id = tasks.createTask(asVerified(owner), form()).id();
        matching.acceptDirect(asVerified(provider), id, 1);
        var request = new SubmitCompletionRequest("交付");
        long first = completion.submitCompletionProof(provider, id, request).getId();
        completion.rejectCompletion(owner, id, first, "补充说明");
        assertThat(tasks.pending(provider, new PageQuery()).items().get(0).nextAction())
                .isEqualTo(TaskNextAction.RESUBMIT);
        long second = completion.submitCompletionProof(provider, id, request).getId();
        denied(() -> completion.confirmCompletion(owner, id, first));
        denied(() -> completion.rejectCompletion(owner, id, first, "旧凭证"));
        jdbc.update("UPDATE completion_proofs SET submitted_at=NOW()-INTERVAL 30 HOUR WHERE id=?", second);
        timeouts.processTimeouts(LocalDateTime.now());
        assertThat(tasks.pending(owner, new PageQuery()).items().get(0).nextAction()).isEqualTo(TaskNextAction.CONFIRM);
        assertThat(text("SELECT confirmation_reminded_at FROM completion_proofs WHERE id=?", second)).isNotNull();
        jdbc.update("UPDATE completion_proofs SET submitted_at=NOW()-INTERVAL 48 HOUR WHERE id=?", second);
        assertThat(tasks.pendingCount(owner)).isZero();
        denied(() -> completion.confirmCompletion(owner, id, second));
        denied(() -> completion.rejectCompletion(owner, id, second, "超时"));
        denied(() -> disputes.open(owner, id, "超时", List.of()));
        timeouts.processTimeouts(LocalDateTime.now());
        timeouts.processTimeouts(LocalDateTime.now());
        assertThat(order(id)).isEqualTo("SETTLED");
        assertThat(eventCount(id, "CONFIRMATION_TIMEOUT_COMPLETED")).isOne();
    }

    @Test
    void requesterCanExtendDuringGracePeriodWithoutEndingNegotiation() {
        var task = tasks.createTask(asVerified(owner), form());
        long id = task.id();
        matching.acceptDirect(asVerified(provider), id, 1);
        var next = task.createdAt().plusDays(30);
        denied(() -> tasks.extend(provider, id, next));
        denied(() -> tasks.extend(owner, id, next.plusSeconds(1)));
        denied(() -> tasks.extend(owner, id, task.deliveryDeadline()));
        negotiations.propose(provider, id, new ProposeNegotiationRequest("无法继续"));
        jdbc.update("UPDATE tasks SET delivery_deadline=NOW()-INTERVAL 23 HOUR WHERE id=?", id);
        tasks.extend(owner, id, next);
        assertThat(tasks.pendingCount(owner)).isOne();
        assertThat(tasks.getTaskDetail(id, owner).deliveryDeadline()).isEqualTo(next);
        assertThat(eventCount(id, "EXTENDED")).isOne();
    }

    @Test
    void expiredRequestsLeaveTheOverviewImmediatelyAndCannotBlockNewRequests() {
        var task = tasks.createTask(asVerified(owner), form());
        long id = task.id();
        matching.acceptDirect(asVerified(provider), id, 1);
        var release = new ProposeNegotiationRequest("没有时间");
        var first = negotiations.propose(provider, id, release);
        assertThat(tasks.pendingCount(owner)).isOne();
        jdbc.update("UPDATE task_negotiations SET expires_at=NOW() WHERE id=?", first.id());
        assertThat(tasks.pendingCount(owner)).isZero();
        var accept = new HandleNegotiationRequest(NegotiationAction.ACCEPT, null);
        assertThatThrownBy(() -> negotiations.handle(owner, id, first.id(), accept))
                .isInstanceOf(BusinessException.class);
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
        var task = tasks.createTask(asVerified(owner), form());
        long id = task.id();
        matching.acceptDirect(asVerified(provider), id, 1);
        var release = new ProposeNegotiationRequest("临时有事");
        negotiations.propose(provider, id, release);
        jdbc.update("UPDATE tasks SET delivery_deadline=NOW()-INTERVAL 1 HOUR WHERE id=?", id);
        var proof = new SubmitCompletionRequest("已提交");
        var first = completion.submitCompletionProof(provider, id, proof);
        assertThat(first.getDeliveryDeadline()).isBefore(first.getSubmittedAt());
        completion.rejectCompletion(owner, id, first.getId(), "请补图");
        var detail = records.readRecord(id, provider);
        assertThat(detail.negotiations().get(0).expiryReason()).isEqualTo(NegotiationExpiry.SUBMITTED);
        assertThat(tasks.getTaskDetail(id, provider).deliveryDeadline())
                .isEqualTo(detail.submissions().get(0).proof().rejectedAt().plusHours(24));
        long second = completion.submitCompletionProof(provider, id, proof).getId();
        completion.rejectCompletion(owner, id, second, "请补说明");
        long third = completion.submitCompletionProof(provider, id, proof).getId();
        assertThatThrownBy(() -> completion.rejectCompletion(owner, id, third, "再补充"))
                .isInstanceOf(BusinessException.class);
        completion.confirmCompletion(owner, id, third);
        assertThat(order(id)).isEqualTo("SETTLED");
    }

    @Test
    void concurrentProposalsAndReleaseVersusSubmissionHaveOnlyOneWinner() throws Exception {
        var task = tasks.createTask(asVerified(owner), form());
        long id = task.id();
        matching.acceptDirect(asVerified(provider), id, 1);
        var release = new ProposeNegotiationRequest("无法交接");
        race(() -> negotiations.propose(owner, id, release),
                () -> negotiations.propose(provider, id, release));
        var pending = records.readRecord(id, owner).negotiations().get(0);
        long responder = pending.initiatorId() == owner ? provider : owner;
        var agree = new HandleNegotiationRequest(NegotiationAction.ACCEPT, null);
        race(() -> negotiations.handle(responder, id, pending.id(), agree),
                () -> completion.submitCompletionProof(provider, id, new SubmitCompletionRequest("完成")));
        var detail = records.readRecord(id, provider);
        var result = detail.negotiations().get(0).status();
        assertThat(result).isEqualTo(detail.submissions().isEmpty()
                ? NegotiationStatus.ACCEPTED : NegotiationStatus.EXPIRED);
        assertThat(order(id)).isEqualTo(detail.submissions().isEmpty() ? "REFUNDED" : "FROZEN");
    }

    @Test
    void deliveryRemindersAreOncePerRoundAndTimeoutRefundsOnce() {
        var task = tasks.createTask(asVerified(owner), form());
        long id = task.id();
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
        long id = tasks.createTask(asVerified(owner), form()).id();
        matching.acceptDirect(asVerified(provider), id, 1);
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
        var task = tasks.createTask(asVerified(owner), form());
        long id = task.id();
        matching.acceptDirect(asVerified(provider), id, 1);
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

    @Test
    void rulingRequiresTheLatestSupplementEvenWhenItContainsOnlyText() {
        long id = tasks.createTask(asVerified(owner), form()).id();
        matching.acceptDirect(asVerified(provider), id, 1);
        long dispute = disputes.open(owner, id, "交付不符", List.of()).getId();
        long admin = user(false, true);
        disputes.claim(admin, dispute);
        long seen = disputes.read(asCaller(admin, UserRole.ADMIN, false), dispute).latestEvidenceId();
        assertThat(seen).isZero();
        disputes.supplement(provider, dispute, "已按要求交付", List.of());
        assertThatThrownBy(() -> disputes.resolve(admin, dispute, DisputeRuling.PROVIDER_BREACH, "未见补证", seen))
                .isInstanceOfSatisfying(BusinessException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.RESOURCE_CONFLICT));
        assertThat(state(id)).isEqualTo("DISPUTED");
        assertThat(order(id)).isEqualTo("FROZEN");
        assertThat(eventCount(id, "DISPUTE_RESOLVED")).isZero();
        assertThat(reviews.publicSummary(provider).providerBreachCount()).isZero();
        long latest = disputes.read(asCaller(admin, UserRole.ADMIN, false), dispute).latestEvidenceId();
        assertThat(latest).isGreaterThan(seen);
        disputes.resolve(admin, dispute, DisputeRuling.FAVOR_PROVIDER, "已核对补证", latest);
        assertThat(order(id)).isEqualTo("SETTLED");
    }

    @Test
    void disputeImagesShareTheTimeOfTheirHistoryEvent() {
        long id = tasks.createTask(asVerified(owner), form()).id();
        matching.acceptDirect(asVerified(provider), id, 1);
        byte[] png = Base64.getDecoder().decode(
                "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8/x8AAwMCAO+aK1cAAAAASUVORK5CYII=");
        var image = new MockMultipartFile("files", "evidence.png", "image/png", png);
        var dispute = disputes.open(owner, id, "无法继续", List.of(image));
        disputes.supplement(provider, dispute.getId(), "已完成部分", List.of(image));

        var detail = disputes.read(owner, dispute.getId());
        assertThat(detail.images()).hasSize(2);
        assertThat(detail.latestEvidenceId()).isPositive();
        assertThat(detail.images().get(0).createdAt()).isEqualTo(dispute.getCreatedAt());
        assertThat(detail.history()).filteredOn(h -> h.eventType() == TaskEventType.DISPUTE_EVIDENCE_ADDED)
                .singleElement()
                .satisfies(h -> assertThat(h.createdAt()).isEqualTo(detail.images().get(1).createdAt()));
    }

    @Test
    void disputeInvalidatesPendingApplicationAndSuspendsCancellationUntilRuling() {
        var task = tasks.createTask(asVerified(owner), form());
        long id = task.id();
        matching.acceptDirect(asVerified(provider), id, 1);
        negotiations.propose(provider, id, new ProposeNegotiationRequest("改期"));
        var dispute = disputes.open(owner, id, "无法继续", List.of());
        expire(id);
        jdbc.update("UPDATE tasks SET delivery_deadline=NOW()-INTERVAL 8 DAY WHERE id=?", id);
        timeouts.processTimeouts(LocalDateTime.now());
        assertThat(order(id)).isEqualTo("FROZEN");
        var detail = records.readRecord(id, owner);
        assertThat(detail.negotiations().get(0).expiryReason()).isEqualTo(NegotiationExpiry.DISPUTED);
        long admin = user(false, true);
        disputes.claim(admin, dispute.getId());
        disputes.resolve(admin, dispute.getId(), DisputeRuling.NO_FAULT_RELEASE, "双方均无过错", 0);
        assertThat(order(id)).isEqualTo("REFUNDED");
        assertThat(state(id)).isEqualTo("CANCELLED");
    }

    @Test
    void invalidDeliveryDeadlinesCannotFreezeFunds() {
        var recruitment = LocalDateTime.now().plusDays(1);
        for (var deadline : List.of(recruitment, recruitment.minusMinutes(1), recruitment.plusDays(30))) {
            var request = new CreateTaskRequest(TaskCategory.ERRAND, null, "取书", "图书馆取书", Campus.仙林, "一楼",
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

    private long eventCount(long id, String event) {
        return count("SELECT COUNT(*) FROM task_histories WHERE task_id=? AND event_type=?", id, event);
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
        return form(title, mode, "到门口领取");
    }

    private CreateTaskRequest form(String title, MatchingMode mode, String hint) {
        return new CreateTaskRequest(TaskCategory.ERRAND, mode, title, "从图书馆取书", Campus.仙林, "图书馆",
                null, LocalDateTime.now().plusDays(2), LocalDateTime.now().plusDays(3),
                RewardType.ONLINE, null, "送到服务台", false,
                hint, 12);
    }

    private long user(boolean verified, boolean admin) {
        String key = UUID.randomUUID().toString();
        String email = key + "@example.test";
        jdbc.update("INSERT INTO users(email,password_hash,role) VALUES(?,?,?)", email, "fixture",
                admin ? "ADMIN" : "USER");
        long id = count("SELECT id FROM users WHERE email=?", email);
        jdbc.update("INSERT INTO point_accounts(user_id,balance) VALUES(?,100)", id);
        jdbc.update("INSERT INTO user_profiles(user_id,nickname) VALUES(?,?)", id, "测试账号");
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
