package com.campusbridge.review;

import com.campusbridge.common.error.ErrorCode;
import com.campusbridge.file.enums.FilePurpose;
import com.campusbridge.review.dto.request.CreateReviewRequest;
import com.campusbridge.review.dto.view.RatingSummary;
import com.campusbridge.review.enums.RevieweeRole;
import com.campusbridge.review.service.ReviewService;
import com.campusbridge.support.MySqlTestSupport;
import java.time.Duration;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.transaction.TestTransaction;
import org.springframework.transaction.annotation.Transactional;

import static com.campusbridge.support.BusinessAssertions.assertRejected;
import static com.campusbridge.support.TestIds.newId;
import static com.campusbridge.support.TestIds.uid;
import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

@Transactional
class TaskReviewMySqlTest extends MySqlTestSupport {
    @Autowired private ReviewService reviews;
    private UUID requester;
    private UUID provider;
    private UUID task;

    @BeforeEach
    void createTask() {
        requester = insertUserWithProfile("发布同学");
        provider = insertUserWithProfile("接单同学");
        jdbc.update("""
                INSERT INTO tasks(id,category,matching_mode,description,campus,location,deadline,
                    delivery_deadline,reward_type,
                    completion_standard,requester_id,title,status,route_hint,provider_id,accepted_at)
                VALUES (?,'ERRAND','DIRECT_ACCEPT','Fixture','仙林','Gate',NOW(),
                    NOW()+INTERVAL 1 DAY,'FREE','Deliver',?,
                    '校内协作','COMPLETED','私密位置',?,NOW())
                """, newId(), requester, provider);
        task = jdbc.queryForObject("SELECT id FROM tasks WHERE requester_id=?", UUID.class, requester);
    }

    @Test
    void roleProfileUsesReceivedReviewsAndAllCompletedTasks() {
        UUID avatar = insertImage(requester, FilePurpose.AVATAR);
        jdbc.update("UPDATE user_profiles SET avatar_file_id=? WHERE user_id=?", avatar, requester);
        insertVerification(requester);
        var request = new CreateReviewRequest(5, "及时送达");
        var review = reviews.createReview(requester, task, request);
        assertThat(review.getRevieweeRole()).isEqualTo(RevieweeRole.PROVIDER);
        reviews.createReview(provider, task, new CreateReviewRequest(2, "未按约出现"));
        var profiles = reviews.publicReputations(Set.of(provider, requester));
        assertThat(profiles.get(requester).verified()).isTrue();
        assertThat(profiles.get(provider).verified()).isFalse();
        var providerSummary = reviews.publicSummary(provider);
        assertThat(providerSummary.averageRating()).isEqualTo(5);
        assertThat(providerSummary.providerPositiveRate()).isOne();
        assertThat(providerSummary.requesterPositiveRate()).isZero();
        assertThat(providerSummary.providerCompletedCount()).isOne();
        assertThat(reviews.publicSummary(requester).requesterCompletedCount()).isOne();
        assertThat(reviews.publicSummary(requester).requesterPositiveRate()).isZero();
        var result = reviews.publicReviews(provider, 1, 10);
        assertThat(result.total()).isOne();
        assertThat(result.items()).singleElement().satisfies(row -> {
            assertThat(row.reviewerNickname()).isEqualTo("发布同学");
            assertThat(row.reviewerVerified()).isTrue();
            assertThat(row.reviewerAvatarUrl()).isEqualTo("/api/v1/users/" + requester + "/avatar");
            assertThat(row.taskTitle()).isEqualTo("校内协作");
            assertThat(row.revieweeRole()).isEqualTo(RevieweeRole.PROVIDER);
        });
        assertRejected(ErrorCode.DUPLICATE_REVIEW, () -> reviews.createReview(requester, task, request));
    }

    @Test
    void reviewNotificationLinksToTheTaskAfterCommit() {
        reviews.createReview(requester, task, new CreateReviewRequest(5, "准时送达"));
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM notifications WHERE receiver_id=?",
                Long.class, provider)).isZero();
        TestTransaction.flagForCommit();
        TestTransaction.end();
        await().atMost(Duration.ofSeconds(10)).untilAsserted(() ->
                assertThat(jdbc.queryForList("""
                        SELECT CONCAT(related_type, ':', BIN_TO_UUID(related_id)) FROM notifications
                        WHERE receiver_id=? AND type='REVIEW_RECEIVED'
                        """, String.class, provider)).containsExactly("TASK:" + task));
    }

    @Test
    void batchCountsSeparateRolesAndIncludesUsersWithoutReviews() {
        UUID unrated = insertUserWithProfile("尚无评价");
        reviews.createReview(provider, task, new CreateReviewRequest(5, "配合及时"));
        complete(provider, requester, 2);
        complete(provider, requester, 4);
        complete(unrated, requester, null);

        var profiles = reviews.publicReputations(Set.of(provider, requester, unrated, uid(999)));
        assertThat(profiles).containsOnlyKeys(requester, provider, unrated);
        var summary = profiles.get(requester).reviewSummary();
        assertThat(summary.averageRating()).isCloseTo(11.0 / 3, org.assertj.core.data.Offset.offset(0.0001));
        assertThat(summary.requesterPositiveRate()).isOne();
        assertThat(summary.providerPositiveRate()).isEqualTo(0.5);
        assertThat(summary.requesterReviewCount()).isOne();
        assertThat(summary.providerReviewCount()).isEqualTo(2);
        assertThat(summary.requesterCompletedCount()).isOne();
        assertThat(summary.providerCompletedCount()).isEqualTo(3);
        assertThat(reviews.publicSummary(requester).providerReviewCount()).isEqualTo(summary.providerReviewCount());
        assertThat(profiles.get(provider).reviewSummary()).isEqualTo(new RatingSummary(0, 2, 0, 1, 0, 0, 0));
        assertThat(profiles.get(unrated).reviewSummary()).isEqualTo(new RatingSummary(0, 1, 0, 0, 0, 0, 0));
        assertThat(reviews.publicReputations(Set.of())).isEmpty();
    }

    private void complete(UUID publisher, UUID worker, Integer rating) {
        String title = UUID.randomUUID().toString();
        jdbc.update("""
                INSERT INTO tasks(id,category,matching_mode,description,campus,location,deadline,
                    delivery_deadline,reward_type,
                    completion_standard,requester_id,title,status,provider_id,accepted_at)
                VALUES (?,'ERRAND','DIRECT_ACCEPT','Fixture','仙林','Gate',NOW(),
                    NOW()+INTERVAL 1 DAY,'FREE','Deliver',?,?,'COMPLETED',?,NOW())
                """, newId(), publisher, title, worker);
        UUID id = jdbc.queryForObject("SELECT id FROM tasks WHERE title=?", UUID.class, title);
        if (rating != null) {
            reviews.createReview(publisher, id, new CreateReviewRequest(rating, "履约记录"));
        }
    }

    @Test
    void unrelatedUsersCannotLeaveReviews() {
        UUID outsider = insertUserWithProfile("第三人");
        var request = new CreateReviewRequest(5, "");
        assertRejected(ErrorCode.ACCESS_DENIED, () -> reviews.createReview(outsider, task, request));
    }
}
