package com.campusbridge.task;

import com.campusbridge.common.page.PageQuery;
import com.campusbridge.discovery.service.TaskDiscoveryService;
import com.campusbridge.discovery.service.UserDiscoveryService;
import com.campusbridge.payment.enums.EscrowStatus;
import com.campusbridge.payment.mapper.PointAccountMapper;
import com.campusbridge.payment.service.PointService;
import com.campusbridge.review.dto.request.CreateReviewRequest;
import com.campusbridge.review.service.ReviewService;
import com.campusbridge.task.dto.request.HandleNegotiationRequest;
import com.campusbridge.task.dto.request.ProposeNegotiationRequest;
import com.campusbridge.task.dto.request.SubmitCompletionRequest;
import com.campusbridge.task.enums.NegotiationAction;
import com.campusbridge.task.enums.NegotiationStatus;
import com.campusbridge.task.enums.TaskStatus;
import com.campusbridge.task.mapper.TaskMapper;
import com.campusbridge.task.service.CompletionService;
import com.campusbridge.task.service.NegotiationService;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.mybatis.spring.SqlSessionTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;

@EnabledIfEnvironmentVariable(named = "CAMPUSBRIDGE_TEST_MYSQL_URL", matches = ".+")
class ReadSnapshotMySqlTest extends TaskMySqlSupport {
    @Autowired private PointService points;
    @Autowired private UserDiscoveryService people;
    @MockitoSpyBean private PointAccountMapper pointAccounts;
    @Autowired private SqlSessionTemplate sql;
    @MockitoSpyBean private TaskMapper mapper;
    @Autowired private ReviewService reviews;
    @Autowired private NegotiationService negotiations;
    @Autowired private TaskDiscoveryService discovery;
    @Autowired private CompletionService completion;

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
        long id = startTask();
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
    void taskDetailKeepsTheSnapshotFromBeforeConcurrentRelease() {
        long id = startTask();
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
}
