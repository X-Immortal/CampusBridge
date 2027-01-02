package com.campusbridge.governance;

import com.campusbridge.account.enums.UserRole;
import com.campusbridge.common.enums.Campus;
import com.campusbridge.common.error.BusinessException;
import com.campusbridge.common.error.ErrorCode;
import com.campusbridge.common.event.ContentReviewWithdrawn;
import com.campusbridge.common.spi.ContentTarget;
import com.campusbridge.community.dto.request.CreatePostRequest;
import com.campusbridge.community.dto.request.UpdatePostRequest;
import com.campusbridge.community.service.PostService;
import com.campusbridge.governance.enums.TicketStatus;
import com.campusbridge.governance.service.ReviewTicketService;
import com.campusbridge.task.dto.request.CreateTaskRequest;
import com.campusbridge.task.enums.CancellationReason;
import com.campusbridge.task.enums.MatchingMode;
import com.campusbridge.task.enums.RewardType;
import com.campusbridge.task.enums.TaskCategory;
import com.campusbridge.task.service.TaskService;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;

import static com.campusbridge.support.BusinessAssertions.assertRejected;
import static com.campusbridge.support.ConcurrentActions.assertSingleWinner;
import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class ContentReviewMySqlTest extends GovernanceMySqlSupport {
    @Autowired private PostService posts;
    @Autowired private TaskService tasks;
    @Autowired private ReviewTicketService tickets;
    @Autowired private ApplicationEventPublisher events;

    @Test
    void approvalWaitsForPostBeforeLockingTheTicketDuringDeletion() throws Exception {
        UUID post = submitPost();
        assertApprovalRejectedAfterWithdrawal(ContentTarget.POST, post, ErrorCode.RESOURCE_CONFLICT,
                () -> posts.deletePost(owner, post));
        assertThat(jdbc.queryForObject("SELECT status FROM posts WHERE id=?", String.class, post)).isEqualTo("DELETED");
    }

    @Test
    void approvalRechecksTaskStateAfterWaitingForWithdrawal() throws Exception {
        UUID task = submitTask();
        assertApprovalRejectedAfterWithdrawal(ContentTarget.TASK, task, ErrorCode.TASK_STATE_CONFLICT,
                () -> tasks.cancelTask(owner, task));
        assertThat(tasks.getTaskDetail(task, owner).cancellationReason())
                .isEqualTo(CancellationReason.REVIEW_WITHDRAWN);
    }

    private void assertApprovalRejectedAfterWithdrawal(ContentTarget target, UUID id, ErrorCode error,
                                                        Runnable withdraw) throws Exception {
        String table = target == ContentTarget.POST ? "posts" : "tasks";
        UUID ticket = pendingTicket(target, id);
        var approval = tx.execute(status -> {
            jdbc.queryForObject("SELECT id FROM " + table + " WHERE id=? FOR UPDATE", UUID.class, id);
            long blockingThread = jdbc.queryForObject("SELECT PS_CURRENT_THREAD_ID()", Long.class);
            var pending = CompletableFuture.runAsync(() ->
                    assertRejected(error, () -> tickets.decide(ticket, admin, true, null)));
            await().atMost(Duration.ofSeconds(5)).until(() -> jdbc.queryForObject("""
                    SELECT EXISTS(
                        SELECT 1 FROM performance_schema.data_lock_waits w
                        JOIN performance_schema.data_locks l ON l.ENGINE_LOCK_ID=w.BLOCKING_ENGINE_LOCK_ID
                        WHERE w.BLOCKING_THREAD_ID=? AND l.OBJECT_SCHEMA=DATABASE()
                          AND l.OBJECT_NAME=? AND l.INDEX_NAME='PRIMARY' AND l.LOCK_TYPE='RECORD')
                    """, Boolean.class, blockingThread, table));
            withdraw.run();
            return pending;
        });
        approval.get(5, TimeUnit.SECONDS);
        assertThat(tickets.get(ticket).getStatus()).isEqualTo(TicketStatus.CANCELLED);
    }

    @Test
    void latestReviewExposesOnlyTheAuthorsCurrentDecision() throws Exception {
        UUID post = submitPost();
        UUID id = pendingTicket(ContentTarget.POST, post);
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
        posts.updatePost(owner, post, new UpdatePostRequest("课程提醒", "周五活动签到", List.of(), null));
        mvc.perform(get(path).header("Authorization", bearer(owner, UserRole.USER)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.status").value("PENDING"))
                .andExpect(jsonPath("$.data.decisionNote").doesNotExist());
    }

    @Test
    void contentReviewNotificationsLinkToTheReviewedPostOrTaskAfterCommit() {
        var submitted = tx.execute(status ->
                Map.of(ContentTarget.POST, submitPost(), ContentTarget.TASK, submitTask()));
        submitted.forEach((type, id) -> tickets.decide(pendingTicket(type, id), admin, true, null));
        await().atMost(Duration.ofSeconds(10)).untilAsserted(() -> {
            var targets = jdbc.queryForList("""
                    SELECT CONCAT(related_type,':',BIN_TO_UUID(related_id)) FROM notifications
                    WHERE receiver_id=? AND type='CONTENT_REVIEWED'
                    """, String.class, owner);
            assertThat(targets).containsExactlyInAnyOrder("POST:" + submitted.get(ContentTarget.POST),
                    "TASK:" + submitted.get(ContentTarget.TASK));
        });
    }

    @Test
    void reviewAndWithdrawalCommitOnlyOneBusinessTransition() throws Exception {
        UUID task = submitTask();
        UUID id = pendingTicket(ContentTarget.TASK, task);
        assertThat(tickets.get(id).getTextSnapshot()).containsEntry("title", "课程提醒");
        assertSingleWinner(() -> tickets.decide(id, admin, true, null), () -> tx.executeWithoutResult(s -> {
            withdraw(task);
            events.publishEvent(new ContentReviewWithdrawn(ContentTarget.TASK, task, owner));
        }), ErrorCode.RESOURCE_CONFLICT, ErrorCode.TASK_STATE_CONFLICT);
        var state = tickets.get(id).getStatus();
        assertThat(state).isIn(TicketStatus.APPROVED, TicketStatus.CANCELLED);
        assertThat(jdbc.queryForObject("SELECT status FROM tasks WHERE id=?", String.class, task))
                .isEqualTo(state == TicketStatus.APPROVED ? "OPEN" : "CANCELLED");
    }

    private UUID submitPost() {
        return posts.createPost(owner, new CreatePostRequest("课程提醒", "活动签到", List.of())).id();
    }

    private UUID submitTask() {
        insertVerification(owner);
        var deadline = LocalDateTime.now().plusDays(1);
        var request = new CreateTaskRequest(TaskCategory.ERRAND, MatchingMode.DIRECT_ACCEPT, "课程提醒", "活动签到",
                Campus.仙林, "教学楼", null, deadline, deadline.plusDays(1), RewardType.FREE, null,
                "到场确认", false, null, null);
        return tasks.createTask(asVerified(owner), request).id();
    }

    private UUID pendingTicket(ContentTarget type, UUID id) {
        return jdbc.queryForObject("SELECT id FROM content_review_tickets"
                + " WHERE target_type=? AND target_id=? AND status='PENDING'", UUID.class, type.name(), id);
    }

    private void withdraw(UUID id) {
        int changed = jdbc.update("""
                UPDATE tasks SET cancelled_at=NOW(), cancellation_reason='REVIEW_WITHDRAWN', status='CANCELLED'
                WHERE id=? AND status='PENDING_REVIEW'
                """, id);
        if (changed != 1) {
            throw new BusinessException(ErrorCode.RESOURCE_CONFLICT);
        }
    }
}
