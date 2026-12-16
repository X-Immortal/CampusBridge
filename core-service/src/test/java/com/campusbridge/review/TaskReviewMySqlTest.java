package com.campusbridge.review;

import com.campusbridge.common.error.BusinessException;
import com.campusbridge.review.dto.request.CreateReviewRequest;
import com.campusbridge.review.dto.view.RatingSummary;
import com.campusbridge.review.enums.RevieweeRole;
import com.campusbridge.review.service.ReviewService;
import java.time.Duration;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.transaction.TestTransaction;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.awaitility.Awaitility.await;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
@EnabledIfEnvironmentVariable(named = "CAMPUSBRIDGE_TEST_MYSQL_URL", matches = ".+")
class TaskReviewMySqlTest {
    @Autowired private ReviewService reviews;
    @Autowired private JdbcTemplate jdbc;
    private long requester;
    private long provider;
    private long task;

    @DynamicPropertySource
    static void mysql(DynamicPropertyRegistry properties) {
        properties.add("spring.datasource.driver-class-name", () -> "com.mysql.cj.jdbc.Driver");
        properties.add("spring.datasource.url", () -> System.getenv("CAMPUSBRIDGE_TEST_MYSQL_URL"));
        properties.add("spring.datasource.username", () -> System.getenv("CAMPUSBRIDGE_TEST_MYSQL_USER"));
        properties.add("spring.datasource.password", () -> System.getenv("CAMPUSBRIDGE_TEST_MYSQL_PASSWORD"));
    }

    @BeforeEach
    void createTask() {
        assertThat(jdbc.queryForObject("SELECT DATABASE()", String.class)).endsWith("_test");
        requester = user("发布同学");
        provider = user("接单同学");
        jdbc.update("""
                INSERT INTO tasks(category,matching_mode,description,campus,location,deadline,
                    delivery_deadline,reward_type,
                    completion_standard,requester_id,title,status,route_hint,provider_id,accepted_at)
                VALUES ('ERRAND','DIRECT_ACCEPT','Fixture','Campus','Gate',NOW(),
                    NOW()+INTERVAL 1 DAY,'FREE','Deliver',?,
                    '校内协作','COMPLETED','私密位置',?,NOW())
                """,
                requester, provider);
        task = jdbc.queryForObject("SELECT id FROM tasks WHERE requester_id=?", Long.class, requester);
    }

    private long user(String nickname) {
        String email = UUID.randomUUID() + "@example.test";
        jdbc.update("INSERT INTO users(email,password_hash) VALUES(?,'unused')", email);
        long id = jdbc.queryForObject("SELECT id FROM users WHERE email=?", Long.class, email);
        jdbc.update("INSERT INTO user_profiles(user_id,nickname) VALUES(?,?)", id, nickname);
        return id;
    }

    @Test
    void roleProfileUsesReceivedReviewsAndAllCompletedTasks() {
        long avatar = image("AVATAR");
        long evidence = image("VERIFICATION");
        jdbc.update("UPDATE user_profiles SET avatar_file_id=? WHERE user_id=?", avatar, requester);
        jdbc.update("INSERT INTO campus_verifications(user_id,real_name_cipher,student_number_cipher,"
                + "student_number_hash,school,evidence_file_id,status) VALUES(?,'test','test',?,'校区',?,'VERIFIED')",
                requester, UUID.randomUUID().toString(), evidence);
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
        assertThatThrownBy(() -> reviews.createReview(requester, task, request)).isInstanceOf(BusinessException.class);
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
                        SELECT CONCAT(related_type, ':', related_id) FROM notifications
                        WHERE receiver_id=? AND type='REVIEW_RECEIVED'
                        """, String.class, provider)).containsExactly("TASK:" + task));
    }

    @Test
    void batchCountsSeparateRolesAndIncludesUsersWithoutReviews() {
        long unrated = user("尚无评价");
        reviews.createReview(provider, task, new CreateReviewRequest(5, "配合及时"));
        complete(provider, requester, 2);
        complete(provider, requester, 4);
        complete(unrated, requester, null);

        var profiles = reviews.publicReputations(Set.of(provider, requester, unrated, -1L));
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

    private void complete(long publisher, long worker, Integer rating) {
        String title = UUID.randomUUID().toString();
        jdbc.update("""
                INSERT INTO tasks(category,matching_mode,description,campus,location,deadline,
                    delivery_deadline,reward_type,
                    completion_standard,requester_id,title,status,provider_id,accepted_at)
                VALUES ('ERRAND','DIRECT_ACCEPT','Fixture','Campus','Gate',NOW(),
                    NOW()+INTERVAL 1 DAY,'FREE','Deliver',?,?,'COMPLETED',?,NOW())
                """, publisher, title, worker);
        long id = jdbc.queryForObject("SELECT id FROM tasks WHERE title=?", Long.class, title);
        if (rating != null) {
            reviews.createReview(publisher, id, new CreateReviewRequest(rating, "履约记录"));
        }
    }

    private long image(String purpose) {
        String path = UUID.randomUUID() + ".png";
        jdbc.update("INSERT INTO files(uploader_id,purpose,relative_path,file_name,content_type,size)"
                + " VALUES(?,?,?,'test.png','image/png',1)", requester, purpose, path);
        return jdbc.queryForObject("SELECT id FROM files WHERE relative_path=?", Long.class, path);
    }

    @Test
    void unrelatedUsersCannotLeaveReviews() {
        long outsider = user("第三人");
        var request = new CreateReviewRequest(5, "");
        assertThatThrownBy(() -> reviews.createReview(outsider, task, request)).isInstanceOf(BusinessException.class);
    }
}
