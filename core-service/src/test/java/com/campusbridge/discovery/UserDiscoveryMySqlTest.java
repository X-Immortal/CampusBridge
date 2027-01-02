package com.campusbridge.discovery;

import com.campusbridge.common.enums.Campus;
import com.campusbridge.discovery.dto.view.UserHomepageView;
import com.campusbridge.discovery.service.UserDiscoveryService;
import com.campusbridge.support.MySqlTestSupport;
import com.campusbridge.task.dto.view.PublicTaskSummary;
import com.campusbridge.task.enums.MatchingMode;
import com.campusbridge.task.enums.TaskStatus;
import java.util.Arrays;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.annotation.Transactional;

import static com.campusbridge.support.TestIds.newId;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

@Transactional
class UserDiscoveryMySqlTest extends MySqlTestSupport {
    @Autowired private UserDiscoveryService discovery;

    @Test
    void publicHomepageKeepsCountsIndependentOfViewersFollowRelationship() {
        UUID owner = insertUserWithProfile("Homepage owner");
        UUID mutualFollower = insertUserWithProfile("Mutual follower");
        UUID incomingOnly = insertUserWithProfile("Follows the owner");
        UUID outgoingOnly = insertUserWithProfile("Followed by the owner");
        UUID stranger = insertUserWithProfile("Unrelated viewer");
        UUID anotherFollower = insertUserWithProfile("Another follower");
        jdbc.update("INSERT INTO user_follows(follower_id,followee_id) VALUES (?,?),(?,?),(?,?),(?,?),(?,?)",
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
        UUID owner = insertUserWithProfile("Task owner");
        String preview = "请".repeat(119) + "📚";
        jdbc.update("""
                INSERT INTO tasks(id,requester_id,category,matching_mode,title,description,campus,location,
                        deadline,delivery_deadline,delivery_location,reward_type,reward_amount,completion_standard,
                        status)
                VALUES (?,?,?,?,?,?,?,?,DATE_ADD(NOW(), INTERVAL 3 DAY),NOW()+INTERVAL 6 DAY,?,?,?,?,?)
                """,
                newId(), owner, "ERRAND", "DIRECT_ACCEPT", "送一份打印稿到文科楼", preview + "下午三点前送到即可。", "仙林", "文学院一层前台",
                        "文科楼", "ONLINE", 12, "送到并拍一张交付照片", "OPEN");
        jdbc.update("""
                INSERT INTO tasks(id,requester_id,category,matching_mode,title,description,campus,location,
                        deadline,delivery_deadline,reward_type,reward_description,completion_standard,
                        status,provider_id,accepted_at)
                VALUES (?,?,?,?,?,?,?,?,DATE_ADD(NOW(), INTERVAL 5 DAY),NOW()+INTERVAL 6 DAY,?,?,?,?,?,NOW())
                """,
                newId(), owner, "TUTORING", "APPLICATION", "陪练一次英文口语", "按课本第二轮对话过一遍。", "鼓楼", "外院共享桌", "OFFLINE",
                        "请一杯咖啡", "完整走完两段对话", "COMPLETED", insertUserWithProfile("Provider"));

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
}
