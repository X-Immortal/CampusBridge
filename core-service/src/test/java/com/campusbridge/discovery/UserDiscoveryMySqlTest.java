package com.campusbridge.discovery;

import com.campusbridge.common.enums.Campus;
import com.campusbridge.discovery.dto.view.UserHomepageView;
import com.campusbridge.discovery.service.UserDiscoveryService;
import com.campusbridge.task.dto.view.PublicTaskSummary;
import com.campusbridge.task.enums.MatchingMode;
import com.campusbridge.task.enums.TaskStatus;
import java.util.Arrays;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
@EnabledIfEnvironmentVariable(named = "CAMPUSBRIDGE_TEST_MYSQL_URL", matches = ".+")
class UserDiscoveryMySqlTest {
    @Autowired private UserDiscoveryService discovery;
    @Autowired private JdbcTemplate db;

    @DynamicPropertySource
    static void database(DynamicPropertyRegistry config) {
        config.add("spring.datasource.driver-class-name", () -> "com.mysql.cj.jdbc.Driver");
        config.add("spring.datasource.url", () -> System.getenv("CAMPUSBRIDGE_TEST_MYSQL_URL"));
        config.add("spring.datasource.username", () -> System.getenv("CAMPUSBRIDGE_TEST_MYSQL_USER"));
        config.add("spring.datasource.password", () -> System.getenv("CAMPUSBRIDGE_TEST_MYSQL_PASSWORD"));
    }

    @Test
    void publicHomepageKeepsCountsIndependentOfViewersFollowRelationship() {
        assertThat(db.queryForObject("SELECT DATABASE()", String.class)).endsWith("_test");
        long owner = user("Homepage owner");
        long mutualFollower = user("Mutual follower");
        long incomingOnly = user("Follows the owner");
        long outgoingOnly = user("Followed by the owner");
        long stranger = user("Unrelated viewer");
        long anotherFollower = user("Another follower");
        db.update("INSERT INTO user_follows(follower_id,followee_id) VALUES (?,?),(?,?),(?,?),(?,?),(?,?)",
                owner, mutualFollower, mutualFollower, owner, incomingOnly, owner,
                owner, outgoingOnly, anotherFollower, owner);

        assertThat(discovery.getUserHomepage(owner, null).nickname()).isEqualTo("Homepage owner");
        assertThat(Arrays.asList(null, owner, stranger, outgoingOnly, incomingOnly, mutualFollower))
                .map(viewer -> discovery.getUserHomepage(owner, viewer))
                .extracting(UserHomepageView::followingCount, UserHomepageView::followerCount,
                        UserHomepageView::followedByCurrentUser, UserHomepageView::mutualFollow)
                .containsExactly(tuple(2L, 3L, false, false), tuple(2L, 3L, false, false),
                        tuple(2L, 3L, false, false), tuple(2L, 3L, false, false),
                        tuple(2L, 3L, true, false), tuple(2L, 3L, true, true));
    }

    @Test
    void publicTasksIncludeTheRouteAndTruncateDescriptionsLikeTheContentFeed() {
        long owner = user("Task owner");
        String preview = "请".repeat(119) + "📚";
        db.update("INSERT INTO tasks(requester_id,category,matching_mode,title,description,campus,location,deadline,"
                + "delivery_deadline,delivery_location,reward_type,reward_amount,completion_standard,status) "
                + "VALUES (?,?,?,?,?,?,?,DATE_ADD(NOW(), INTERVAL 3 DAY),NOW()+INTERVAL 6 DAY,?,?,?,?,?)",
                owner, "ERRAND", "DIRECT_ACCEPT", "送一份打印稿到文科楼", preview + "下午三点前送到即可。",
                "仙林", "文学院一层前台", "文科楼", "ONLINE", 12, "送到并拍一张交付照片", "OPEN");
        db.update("INSERT INTO tasks(requester_id,category,matching_mode,title,description,campus,location,deadline,"
                + "delivery_deadline,reward_type,reward_description,completion_standard,"
                + "status,provider_id,accepted_at) "
                + "VALUES (?,?,?,?,?,?,?,DATE_ADD(NOW(), INTERVAL 5 DAY),NOW()+INTERVAL 6 DAY,?,?,?,?,?,NOW())",
                owner, "TUTORING", "APPLICATION", "陪练一次英文口语", "按课本第二轮对话过一遍。",
                "鼓楼", "外院共享桌", "OFFLINE", "请一杯咖啡", "完整走完两段对话", "COMPLETED", user("Provider"));

        assertThat(discovery.publicTasks(owner, 1, 10).items())
                .extracting(PublicTaskSummary::title, PublicTaskSummary::rewardAmount,
                        PublicTaskSummary::rewardDescription, PublicTaskSummary::campus,
                        PublicTaskSummary::location, PublicTaskSummary::deliveryLocation, PublicTaskSummary::status,
                        PublicTaskSummary::matchingMode, PublicTaskSummary::summary)
                .containsExactly(
                        tuple("陪练一次英文口语", null, "请一杯咖啡", Campus.鼓楼, "外院共享桌", null,
                                TaskStatus.COMPLETED, MatchingMode.APPLICATION, "按课本第二轮对话过一遍。"),
                        tuple("送一份打印稿到文科楼", 12, null, Campus.仙林, "文学院一层前台", "文科楼",
                                TaskStatus.OPEN, MatchingMode.DIRECT_ACCEPT, preview + "..."));
    }

    private long user(String nickname) {
        String email = UUID.randomUUID() + "@example.test";
        db.update("INSERT INTO users(email,password_hash) VALUES (?,'unused')", email);
        long id = db.queryForObject("SELECT id FROM users WHERE email=?", Long.class, email);
        db.update("INSERT INTO user_profiles(user_id,nickname) VALUES (?,?)", id, nickname);
        return id;
    }
}
