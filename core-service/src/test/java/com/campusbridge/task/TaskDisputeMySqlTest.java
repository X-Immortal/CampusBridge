package com.campusbridge.task;

import com.campusbridge.account.enums.UserRole;
import com.campusbridge.common.error.ErrorCode;
import com.campusbridge.review.service.ReviewService;
import com.campusbridge.task.dto.request.ProposeNegotiationRequest;
import com.campusbridge.task.dto.request.SubmitCompletionRequest;
import com.campusbridge.task.enums.DisputeRuling;
import com.campusbridge.task.enums.NegotiationExpiry;
import com.campusbridge.task.enums.TaskEventType;
import com.campusbridge.task.enums.TaskStatus;
import com.campusbridge.task.service.CompletionService;
import com.campusbridge.task.service.DisputeService;
import com.campusbridge.task.service.NegotiationService;
import com.campusbridge.task.service.TaskReadService;
import com.campusbridge.task.service.TaskTimeoutService;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;

import static com.campusbridge.support.BusinessAssertions.assertRejected;
import static com.campusbridge.support.ConcurrentActions.assertSingleWinner;
import static com.campusbridge.support.TestImages.png;
import static org.assertj.core.api.Assertions.assertThat;

@EnabledIfEnvironmentVariable(named = "CAMPUSBRIDGE_TEST_MYSQL_URL", matches = ".+")
class TaskDisputeMySqlTest extends TaskMySqlSupport {
    @Autowired private TaskReadService records;
    @Autowired private ReviewService reviews;
    @Autowired private CompletionService completion;
    @Autowired private DisputeService disputes;
    @Autowired private TaskTimeoutService timeouts;
    @Autowired private NegotiationService negotiations;

    @ParameterizedTest
    @CsvSource({"NO_FAULT_RELEASE,CANCELLED,0,0", "FAVOR_PROVIDER,COMPLETED,0,0",
            "PROVIDER_BREACH,CANCELLED,0,1", "REQUESTER_BREACH_SETTLED,COMPLETED,1,0",
            "REQUESTER_BREACH_REFUNDED,CANCELLED,1,0"})
    void disputeSuspendsClockAndResolvesOnlyOnce(DisputeRuling ruling, String end, int requester, int worker)
            throws Exception {
        long admin = fundedUser(UserRole.ADMIN);
        long id = startTask();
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
        assertRejected(ErrorCode.TASK_STATE_CONFLICT, () -> disputes.resolve(admin, d, ruling, "未认领", 0));
        assertRejected(ErrorCode.TASK_NOT_FOUND, () -> disputes.read(asCaller(admin, UserRole.ADMIN, false), d));
        disputes.claim(admin, d);
        var evidence = disputes.read(admin, d);
        assertThat(evidence.history()).isNotEmpty();
        long latest = evidence.latestEvidenceId();
        assertThat(latest).isPositive();
        long other = fundedUser(UserRole.ADMIN);
        assertRejected(ErrorCode.TASK_NOT_FOUND, () -> disputes.read(asCaller(other, UserRole.ADMIN, false), d));
        assertRejected(ErrorCode.ACCESS_DENIED, () -> disputes.resolve(other, d, ruling, "其他管理员", latest));
        assertSingleWinner(() -> disputes.resolve(admin, d, ruling, "已核对", latest),
                () -> disputes.resolve(admin, d, ruling, "重复裁决", latest),
                ErrorCode.TASK_STATE_CONFLICT);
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
    void rulingRequiresTheLatestSupplementEvenWhenItContainsOnlyText() {
        long id = startTask();
        long dispute = disputes.open(owner, id, "交付不符", List.of()).getId();
        long admin = fundedUser(UserRole.ADMIN);
        disputes.claim(admin, dispute);
        long seen = disputes.read(asCaller(admin, UserRole.ADMIN, false), dispute).latestEvidenceId();
        assertThat(seen).isZero();
        disputes.supplement(provider, dispute, "已按要求交付", List.of());
        assertRejected(ErrorCode.RESOURCE_CONFLICT,
                () -> disputes.resolve(admin, dispute, DisputeRuling.PROVIDER_BREACH, "未见补证", seen));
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
        long id = startTask();
        var image = png("files", "evidence.png");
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
        long id = startTask();
        negotiations.propose(provider, id, new ProposeNegotiationRequest("改期"));
        var dispute = disputes.open(owner, id, "无法继续", List.of());
        expire(id);
        jdbc.update("UPDATE tasks SET delivery_deadline=NOW()-INTERVAL 8 DAY WHERE id=?", id);
        timeouts.processTimeouts(LocalDateTime.now());
        assertThat(order(id)).isEqualTo("FROZEN");
        var detail = records.readRecord(id, owner);
        assertThat(detail.negotiations().get(0).expiryReason()).isEqualTo(NegotiationExpiry.DISPUTED);
        long admin = fundedUser(UserRole.ADMIN);
        disputes.claim(admin, dispute.getId());
        disputes.resolve(admin, dispute.getId(), DisputeRuling.NO_FAULT_RELEASE, "双方均无过错", 0);
        assertThat(order(id)).isEqualTo("REFUNDED");
        assertThat(state(id)).isEqualTo("CANCELLED");
    }
}
