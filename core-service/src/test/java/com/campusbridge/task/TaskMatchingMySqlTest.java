package com.campusbridge.task;

import com.campusbridge.account.enums.UserRole;
import com.campusbridge.account.service.AccountAdminService;
import com.campusbridge.common.enums.Campus;
import com.campusbridge.common.error.ErrorCode;
import com.campusbridge.common.page.PageQuery;
import com.campusbridge.governance.service.ReviewTicketService;
import com.campusbridge.review.dto.request.CreateReviewRequest;
import com.campusbridge.review.service.ReviewService;
import com.campusbridge.task.dto.request.CreateTaskApplicationRequest;
import com.campusbridge.task.dto.request.HandleNegotiationRequest;
import com.campusbridge.task.dto.request.ProposeNegotiationRequest;
import com.campusbridge.task.dto.request.SubmitCompletionRequest;
import com.campusbridge.task.enums.ApplicationStatus;
import com.campusbridge.task.enums.NegotiationAction;
import com.campusbridge.task.enums.TaskNextAction;
import com.campusbridge.task.enums.TaskStatus;
import com.campusbridge.task.service.CompletionService;
import com.campusbridge.task.service.NegotiationService;
import com.campusbridge.task.service.TaskReadService;
import com.campusbridge.task.spi.TaskReportHandler;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;

import static com.campusbridge.support.BusinessAssertions.assertRejected;
import static com.campusbridge.support.ConcurrentActions.assertSingleWinner;
import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

@EnabledIfEnvironmentVariable(named = "CAMPUSBRIDGE_TEST_MYSQL_URL", matches = ".+")
class TaskMatchingMySqlTest extends TaskMySqlSupport {
    @Autowired private TaskReportHandler reports;
    @Autowired private AccountAdminService accountAdmin;
    @Autowired private ReviewTicketService tickets;
    @Autowired private ReviewService reviews;
    @Autowired private CompletionService completion;
    @Autowired private NegotiationService negotiations;
    @Autowired private TaskReadService records;

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void cancellingRecruitmentKeepsTheApplicationVisibleToItsApplicant(boolean report) {
        long id = recruiting();
        long application = apply(id, provider);
        if (report) {
            reports.punish(id, fundedUser(UserRole.ADMIN), "举报成立");
        } else {
            tasks.cancelTask(owner, id);
        }
        assertCancelledApplication(provider, application, TaskStatus.CANCELLED);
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

    @Test
    void validCandidatesFollowBansAndApplicationsKeepIndependentIds() {
        long id = recruiting();
        long first = apply(id, provider);
        matching.withdrawApplication(provider, first);
        long second = apply(id, provider);
        assertThat(second).isNotEqualTo(first);
        assertRejected(ErrorCode.TASK_STATE_CONFLICT, () -> matching.acceptApplication(owner, id, first, 1));
        assertRejected(ErrorCode.TASK_STATE_CONFLICT, () -> tasks.edit(asVerified(owner), id, edit("修改", 1, 12)));
        assertThat(tasks.pendingCount(owner)).isOne();
        jdbc.update("UPDATE users SET enabled=0 WHERE id=?", provider);
        assertThat(matching.listApplications(owner, id)).isEmpty();
        assertThat(tasks.pendingCount(owner)).isZero();
        assertRejected(ErrorCode.TASK_STATE_CONFLICT, () -> matching.acceptApplication(owner, id, second, 1));
        assertRejected(ErrorCode.CONTENT_BLOCKED, () -> tasks.edit(asVerified(owner), id, edit("13900001111", 1, 12)));
        jdbc.update("UPDATE users SET disabled_until=NOW() WHERE id=?", provider);
        assertThat(tasks.pendingCount(owner)).isZero();
        assertThat(matching.listApplications(owner, id)).isEmpty();
        assertRejected(ErrorCode.TASK_STATE_CONFLICT, () -> matching.acceptApplication(owner, id, second, 1));
        accountAdmin.restoreExpiredAccounts();
        assertThat(tasks.pendingCount(owner)).isOne();
        assertThat(matching.listApplications(owner, id)).singleElement()
                .satisfies(a -> assertThat(a.applicationId()).isEqualTo(second));
        assertRejected(ErrorCode.TASK_STATE_CONFLICT, () -> tasks.edit(asVerified(owner), id, edit("修改", 1, 12)));
        jdbc.update("UPDATE users SET enabled=0, disabled_until=NULL WHERE id=?", provider);
        tasks.edit(asVerified(owner), id, edit("签到路线", 1, 12));
        jdbc.update("UPDATE users SET enabled=1 WHERE id=?", provider);
        var rows = matching.listMyApplications(provider);
        assertThat(rows).hasSize(2);
        assertThat(rows.get(0).application().status()).isEqualTo(ApplicationStatus.CANCELLED);
        assertThat(rows.get(0).application().handledAt()).isNotNull();
        assertThat(rows.get(0).task()).isNull();
        tickets.decide(pendingTicket(id), fundedUser(UserRole.ADMIN), true, null);
        assertRejected(ErrorCode.TASK_STATE_CONFLICT, () -> apply(id, provider));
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
            assertRejected(ErrorCode.ACCESS_DENIED, () -> matching.acceptDirect(asVerified(provider), direct, 1));
            var expected = banned == owner ? ErrorCode.ACCESS_DENIED : ErrorCode.TASK_STATE_CONFLICT;
            assertRejected(expected, () -> matching.acceptApplication(owner, id, application, 1));
            assertThat(state(id)).isEqualTo("OPEN");
            assertThat(order(direct)).isEqualTo("FROZEN");
            jdbc.update("UPDATE users SET enabled=1 WHERE id=?", banned);
        }
        matching.acceptApplication(owner, id, application, 1);
    }

    @Test
    void editsRaceWithApplicationsAndDirectAcceptance() throws Exception {
        long id = recruiting();
        assertSingleWinner(() -> tasks.edit(asVerified(owner), id, edit("新约定", 1, 12)),
                () -> apply(id, provider),
                ErrorCode.TASK_STATE_CONFLICT);
        var task = tasks.getTaskDetail(id, owner);
        assertThat(task.candidateCount()).isEqualTo(task.termsVersion() == 1 ? 1 : 0);
        long direct = tasks.createTask(asVerified(owner), form()).id();
        assertSingleWinner(() -> tasks.edit(asVerified(owner), direct, edit("新约定", 1, 12)),
                () -> matching.acceptDirect(asVerified(provider), direct, 1),
                ErrorCode.TASK_STATE_CONFLICT);
        var result = tasks.getTaskDetail(direct, owner);
        assertThat(result.status()).isEqualTo(result.termsVersion() == 1 ? TaskStatus.IN_PROGRESS : TaskStatus.OPEN);
    }

    @Test
    void simultaneousDirectAcceptConfirmationAndReviewsHaveOneWinnerEach() throws Exception {
        long rival = verifiedUser();
        long id = tasks.createTask(asVerified(owner), form()).id();
        assertRejected(ErrorCode.INVALID_REQUEST, () -> matching.acceptDirect(asVerified(owner), id, 1));
        assertRejected(ErrorCode.VERIFICATION_REQUIRED,
                () -> matching.acceptDirect(asCaller(rival, UserRole.USER, false), id, 1));
        assertSingleWinner(() -> matching.acceptDirect(asVerified(provider), id, 1),
                () -> matching.acceptDirect(asVerified(rival), id, 1),
                ErrorCode.TASK_STATE_CONFLICT);
        long winner = count("SELECT provider_id FROM tasks WHERE id=?", id);
        assertRejected(ErrorCode.TASK_STATE_CONFLICT, () -> tasks.cancelTask(owner, id));
        assertRejected(ErrorCode.ACCESS_DENIED,
                () -> completion.submitCompletionProof(owner, id, new SubmitCompletionRequest("越权")));
        long proof = completion.submitCompletionProof(winner, id, new SubmitCompletionRequest("已送到")).getId();
        assertRejected(ErrorCode.ACCESS_DENIED, () -> completion.confirmCompletion(winner, id, proof));
        assertSingleWinner(() -> completion.confirmCompletion(owner, id, proof),
                () -> completion.confirmCompletion(owner, id, proof),
                ErrorCode.TASK_STATE_CONFLICT);
        assertThat(order(id)).isEqualTo("SETTLED");
        assertThat(eventCount(id, "COMPLETION_CONFIRMED")).isOne();
        assertThat(count("SELECT balance FROM point_accounts WHERE user_id=?", winner)).isEqualTo(112);
        var review = new CreateReviewRequest(5, "送达及时");
        assertSingleWinner(() -> reviews.createReview(winner, id, review),
                () -> reviews.createReview(winner, id, review),
                ErrorCode.DUPLICATE_REVIEW);
        reviews.createReview(owner, id, review);
        assertThat(reviews.listReviews(id, owner)).hasSize(2);
    }

    @Test
    void selectionCountsTasksBeforePagingAndReleaseNeverReopensRecruitment() throws Exception {
        long id = recruiting();
        long other = verifiedUser();
        long first = apply(id, provider);
        long second = apply(id, other);
        var page = new PageQuery();
        page.setSize(1);
        assertThat(tasks.pending(owner, page).items()).singleElement().satisfies(row -> {
            assertThat(row.candidateCount()).isEqualTo(2);
            assertThat(row.nextAction()).isEqualTo(TaskNextAction.SELECT_PROVIDER);
        });
        assertThat(tasks.pendingCount(owner)).isOne();
        assertSingleWinner(() -> matching.acceptApplication(owner, id, first, 1),
                () -> matching.acceptApplication(owner, id, second, 1),
                ErrorCode.TASK_STATE_CONFLICT);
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
        assertRejected(ErrorCode.TASK_STATE_CONFLICT, () -> apply(id, other));
        assertRejected(ErrorCode.TASK_STATE_CONFLICT,
                () -> reviews.createReview(owner, id, new CreateReviewRequest(5, null)));
    }
}
