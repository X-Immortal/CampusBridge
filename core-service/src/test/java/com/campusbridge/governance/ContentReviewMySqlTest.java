package com.campusbridge.governance;

import com.campusbridge.account.enums.UserRole;
import com.campusbridge.common.error.BusinessException;
import com.campusbridge.common.error.ErrorCode;
import com.campusbridge.common.event.ContentReviewRequested;
import com.campusbridge.common.event.ContentReviewWithdrawn;
import com.campusbridge.common.spi.ContentTarget;
import com.campusbridge.community.dto.request.CreatePostRequest;
import com.campusbridge.community.service.PostService;
import com.campusbridge.governance.enums.TicketStatus;
import com.campusbridge.governance.service.ReviewTicketService;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;

import static com.campusbridge.support.ConcurrentActions.assertSingleWinner;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.awaitility.Awaitility.await;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@EnabledIfEnvironmentVariable(named = "CAMPUSBRIDGE_TEST_MYSQL_URL", matches = ".+")
class ContentReviewMySqlTest extends GovernanceMySqlSupport {
    @Autowired private PostService posts;
    @Autowired private ReviewTicketService tickets;
    @Autowired private ApplicationEventPublisher events;

    @Test
    void approvalWaitsForPostBeforeLockingTheTicketDuringDeletion() throws Exception {
        long post = posts.createPost(owner, new CreatePostRequest("课程提醒", "活动签到", List.of())).id();
        long ticket = jdbc.queryForObject(
                "SELECT id FROM content_review_tickets WHERE target_type='POST' AND target_id=?",
                Long.class, post);
        var approval = tx.execute(status -> {
            jdbc.queryForObject("SELECT id FROM posts WHERE id=? FOR UPDATE", Long.class, post);
            var pending = CompletableFuture.runAsync(() ->
                    assertThatThrownBy(() -> tickets.decide(ticket, admin, true, null))
                            .isInstanceOfSatisfying(BusinessException.class,
                                    ex -> assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.RESOURCE_CONFLICT)));
            await().atMost(Duration.ofSeconds(5)).until(() -> jdbc.queryForObject("""
                    SELECT EXISTS(SELECT 1 FROM performance_schema.data_locks
                      WHERE OBJECT_SCHEMA=DATABASE() AND OBJECT_NAME='posts' AND INDEX_NAME='PRIMARY'
                        AND LOCK_DATA=? AND LOCK_STATUS='WAITING')
                    """, Boolean.class, Long.toString(post)));
            posts.deletePost(owner, post);
            return pending;
        });
        approval.get(5, TimeUnit.SECONDS);
        assertThat(tickets.get(ticket).getStatus()).isEqualTo(TicketStatus.CANCELLED);
        assertThat(jdbc.queryForObject("SELECT status FROM posts WHERE id=?", String.class, post)).isEqualTo("DELETED");
    }

    @Test
    void latestReviewExposesOnlyTheAuthorsCurrentDecision() throws Exception {
        String title = UUID.randomUUID().toString();
        jdbc.update("INSERT INTO posts(author_id,title,content,status) VALUES(?,?,'正文','PENDING_REVIEW')",
                owner, title);
        long post = jdbc.queryForObject("SELECT id FROM posts WHERE title=?", Long.class, title);
        tx.executeWithoutResult(s -> events.publishEvent(new ContentReviewRequested(
                ContentTarget.POST, post, owner, Map.of("title", title), List.of(), "审核内部原因")));
        long id = jdbc.queryForObject("SELECT id FROM content_review_tickets WHERE target_type='POST' AND target_id=?",
                Long.class, post);
        tickets.decide(id, admin, false, "请补充时间");
        String path = "/users/me/content-reviews/POST/" + post;
        mvc.perform(get(path)).andExpect(status().isUnauthorized());
        mvc.perform(get(path).header("Authorization", bearer(reporter, UserRole.USER)))
                .andExpect(status().isNotFound());
        mvc.perform(get(path).header("Authorization", bearer(owner, UserRole.USER)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.decisionNote").value("请补充时间"))
                .andExpect(jsonPath("$.data.handlerId").doesNotHaveJsonPath())
                .andExpect(jsonPath("$.data.hitReason").doesNotHaveJsonPath())
                .andExpect(jsonPath("$.data.textSnapshot").doesNotHaveJsonPath());
        jdbc.update("UPDATE posts SET status='PENDING_REVIEW' WHERE id=?", post);
        tx.executeWithoutResult(s -> events.publishEvent(new ContentReviewRequested(
                ContentTarget.POST, post, owner, Map.of("title", title), List.of(), "再次送审")));
        mvc.perform(get(path).header("Authorization", bearer(owner, UserRole.USER)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.status").value("PENDING"))
                .andExpect(jsonPath("$.data.decisionNote").doesNotExist());
    }

    @Test
    void contentReviewNotificationsLinkToTheReviewedPostOrTaskAfterCommit() {
        String title = UUID.randomUUID().toString();
        jdbc.update("INSERT INTO posts(author_id,title,content,status) VALUES(?,?,'待审核正文','PENDING_REVIEW')",
                owner, title);
        long post = jdbc.queryForObject("SELECT id FROM posts WHERE author_id=? AND title=?", Long.class, owner, title);
        jdbc.update("""
                INSERT INTO tasks(category, matching_mode, description, campus, location, deadline,
                    delivery_deadline, reward_type,
                    completion_standard, requester_id, title, status)
                VALUES ('ERRAND','DIRECT_ACCEPT','Fixture','仙林','Gate',
                    NOW()+INTERVAL 1 DAY,
                    NOW()+INTERVAL 2 DAY,'FREE',
                        'Deliver',?,?,'PENDING_REVIEW')
                """, owner, title);
        long task = jdbc.queryForObject("SELECT id FROM tasks WHERE requester_id=? AND title=?", Long.class,
                owner, title);
        tx.executeWithoutResult(s -> {
            events.publishEvent(new ContentReviewRequested(ContentTarget.POST, post, owner, Map.of("title", title),
                    List.of(), "待审核"));
            events.publishEvent(new ContentReviewRequested(ContentTarget.TASK, task, owner,
                Map.of("title", title, "termsVersion", 1),
                    List.of(), "待审核"));
        });
        for (var type : ContentTarget.values()) {
            long target = type == ContentTarget.POST ? post : task;
            long ticket = jdbc.queryForObject(
                    "SELECT id FROM content_review_tickets WHERE target_type=? AND target_id=?",
                    Long.class, type.name(), target);
            tickets.decide(ticket, admin, true, null);
        }
        await().atMost(Duration.ofSeconds(10)).untilAsserted(() -> {
            var targets = jdbc.queryForList("""
                    SELECT CONCAT(related_type,':',related_id) FROM notifications
                    WHERE receiver_id=? AND type='CONTENT_REVIEWED'
                    """, String.class, owner);
            assertThat(targets).containsExactlyInAnyOrder("POST:" + post, "TASK:" + task);
        });
    }

    @Test
    void reviewAndWithdrawalCommitOnlyOneBusinessTransition() throws Exception {
        String title = UUID.randomUUID().toString();
        jdbc.update("""
                INSERT INTO tasks(category,matching_mode,description,campus,location,deadline,
                    delivery_deadline,reward_type,
                    completion_standard,requester_id,title,status)
                VALUES ('ERRAND','DIRECT_ACCEPT','Fixture','仙林','Gate',
                    NOW()+INTERVAL 1 DAY,
                    NOW()+INTERVAL 2 DAY,'FREE','Deliver',?,?,'PENDING_REVIEW')
                """, owner, title);
        long task = jdbc.queryForObject("SELECT id FROM tasks WHERE title=?", Long.class, title);
        var requested = new ContentReviewRequested(ContentTarget.TASK, task, owner,
                Map.of("title", title, "termsVersion", 1),
                List.of(), "签到");
        tx.executeWithoutResult(s -> events.publishEvent(requested));
        long id = jdbc.queryForObject("SELECT id FROM content_review_tickets WHERE target_type='TASK' AND target_id=?",
                Long.class, task);
        assertThat(tickets.get(id).getTextSnapshot()).containsEntry("title", title);
        assertSingleWinner(() -> tickets.decide(id, admin, true, null), () -> tx.executeWithoutResult(s -> {
            withdraw(task);
            events.publishEvent(new ContentReviewWithdrawn(ContentTarget.TASK, task, owner));
        }), ErrorCode.RESOURCE_CONFLICT, ErrorCode.TASK_STATE_CONFLICT);
        var state = tickets.get(id).getStatus();
        assertThat(state).isIn(TicketStatus.APPROVED, TicketStatus.CANCELLED);
        assertThat(jdbc.queryForObject("SELECT status FROM tasks WHERE id=?", String.class, task))
                .isEqualTo(state == TicketStatus.APPROVED ? "OPEN" : "CANCELLED");
    }

    private void withdraw(long id) {
        int changed = jdbc.update("""
                UPDATE tasks SET cancelled_at=NOW(), cancellation_reason='REVIEW_WITHDRAWN', status='CANCELLED'
                WHERE id=? AND status='PENDING_REVIEW'
                """, id);
        if (changed != 1) {
            throw new BusinessException(ErrorCode.RESOURCE_CONFLICT);
        }
    }
}
