package com.campusbridge.community;

import com.campusbridge.account.enums.UserRole;
import com.campusbridge.common.error.ErrorCode;
import com.campusbridge.common.event.ContentReviewRequested;
import com.campusbridge.common.spi.ReportTarget;
import com.campusbridge.community.dto.request.CreatePostRequest;
import com.campusbridge.community.dto.request.CreateReplyRequest;
import com.campusbridge.community.dto.request.UpdatePostRequest;
import com.campusbridge.community.enums.PostStatus;
import com.campusbridge.community.service.InteractionService;
import com.campusbridge.community.service.ReplyService;
import com.campusbridge.community.spi.PostReportHandler;
import com.campusbridge.community.spi.ReplyReportHandler;
import com.campusbridge.governance.dto.request.CreateReport;
import com.campusbridge.governance.enums.TicketStatus;
import com.campusbridge.governance.service.ReportDecisionService;
import com.campusbridge.governance.service.ReviewTicketService;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.event.ApplicationEvents;

import static com.campusbridge.support.BusinessAssertions.assertRejected;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

@EnabledIfEnvironmentVariable(named = "CAMPUSBRIDGE_TEST_MYSQL_URL", matches = ".+")
class PostModerationMySqlTest extends CommunityMySqlSupport {
    @Autowired private ReplyService replies;
    @Autowired private ReviewTicketService tickets;
    @Autowired private ApplicationEvents events;
    @Autowired private InteractionService interactions;
    @Autowired private PostReportHandler postReport;
    @Autowired private ReportDecisionService reports;
    @Autowired private ReplyReportHandler replyReport;

    @Test
    void authorCanCloseAndReopenWithoutChangingThePostContent() {
        var created = posts.createPost(owner, new CreatePostRequest("求助", "课程资料", List.of("课程交流")));
        long postId = created.id();

        assertRejected(ErrorCode.ACCESS_DENIED, () -> posts.closePost(peer, postId));
        assertThat(posts.closePost(owner, postId).status()).isEqualTo(PostStatus.CLOSED);
        assertThat(posts.detail(postId, null, false).post().content()).isEqualTo(created.content());
        assertRejected(ErrorCode.ACCESS_DENIED, () -> posts.reopenPost(peer, postId));

        var reopened = posts.reopenPost(owner, postId);
        assertThat(reopened.status()).isEqualTo(PostStatus.PUBLISHED);
        assertThat(reopened.title()).isEqualTo(created.title());
        assertThat(reopened.content()).isEqualTo(created.content());
    }

    @Test
    void closedCommentsSurviveApprovalAndResubmissionAfterRejection() {
        long id = posts.createPost(owner, new CreatePostRequest("资料", "课程信息", List.of())).id();
        posts.closePost(owner, id);
        var edit = new UpdatePostRequest("报名", "活动签到", List.of(), null);
        assertThat(posts.updatePost(owner, id, edit).status()).isEqualTo(PostStatus.PENDING_REVIEW);
        tickets.decide(pendingTicket(id), admin, true, null);
        assertThat(posts.detail(id, null, false).post().status()).isEqualTo(PostStatus.CLOSED);
        assertThat(posts.listByAuthor(owner, null, true, null, null, PostStatus.CLOSED, 1, 10).total()).isOne();
        assertThat(posts.listByAuthor(owner, null, true, null, null, PostStatus.PUBLISHED, 1, 10).total()).isZero();
        var reply = new CreateReplyRequest(null, "收到");
        assertRejected(ErrorCode.POST_NOT_FOUND, () -> replies.createReply(peer, id, reply));

        posts.updatePost(owner, id, edit);
        tickets.decide(pendingTicket(id), admin, false, "请修改");
        var revised = posts.updatePost(owner, id, new UpdatePostRequest("资料", "已更新", List.of(), null));
        assertThat(revised.status()).isEqualTo(PostStatus.CLOSED);
        assertRejected(ErrorCode.POST_NOT_FOUND, () -> replies.createReply(peer, id, reply));
        posts.reopenPost(owner, id);
        assertThat(replies.createReply(peer, id, reply).id()).isPositive();
    }

    @Test
    void reviewSnapshotPrecedesApprovalAndRejectedPostsCanBeResubmitted() {
        var pending = posts.createPost(owner, new CreatePostRequest("操作", "活动安排", List.of(" 签到 ")));
        assertThat(pending.status()).isEqualTo(PostStatus.PENDING_REVIEW);
        assertThat(events.stream(ContentReviewRequested.class)).singleElement().satisfies(event -> {
            assertThat(event.targetId()).isEqualTo(pending.id());
            assertThat(event.textSnapshot()).containsEntry("content", "活动安排").containsEntry("tags", List.of("签到"));
        });
        assertRejected(ErrorCode.POST_NOT_FOUND, () -> posts.detail(pending.id(), peer, false));
        assertThat(posts.detail(pending.id(), asCaller(admin, UserRole.ADMIN, false), false).post().status())
                .isEqualTo(PostStatus.PENDING_REVIEW);
        long firstTicket = pendingTicket(pending.id());
        assertThat(tickets.get(firstTicket).getTextSnapshot()).containsEntry("tags", List.of("签到"));
        assertThat(tickets.decide(firstTicket, admin, false, "需要修改").getStatus()).isEqualTo(TicketStatus.REJECTED);
        var updated = posts.updatePost(owner, pending.id(), new UpdatePostRequest("标题", "已按规则修改", List.of(), null));
        assertThat(updated.status()).isEqualTo(PostStatus.PUBLISHED);
        assertThat(updated.tags()).isEmpty();
        updated = posts.updatePost(owner, pending.id(), new UpdatePostRequest("标题", "代取证相关讨论", List.of("讨论"), null));
        assertThat(updated.status()).isEqualTo(PostStatus.PENDING_REVIEW);
        long nextTicket = pendingTicket(pending.id());
        assertThat(nextTicket).isNotEqualTo(firstTicket);
        assertThat(tickets.decide(nextTicket, admin, true, null).getStatus()).isEqualTo(TicketStatus.APPROVED);
        posts.deletePost(owner, pending.id());
        assertRejected(ErrorCode.POST_NOT_FOUND, () -> posts.detail(pending.id(), owner, false));
        assertThat(posts.detail(pending.id(), asCaller(admin, UserRole.ADMIN, false), true).post().status())
                .isEqualTo(PostStatus.DELETED);
    }

    @Test
    void reportsCaptureContentAndHidingThePinnedReplyUpdatesPostCounters() {
        var post = posts.createPost(owner, new CreatePostRequest("求助", "课程资料", List.of("课程交流")));
        long postId = post.id();
        assertRejected(ErrorCode.CONTENT_BLOCKED,
                () -> replies.createReply(peer, postId, new CreateReplyRequest(null, "加我")));
        var reply = replies.createReply(peer, postId, new CreateReplyRequest(null, "图书馆有参考书"));
        replies.createReply(owner, postId, new CreateReplyRequest(reply.id(), "感谢提醒"));
        interactions.pinReply(owner, postId, reply.id());
        assertThat(replyReport.snapshot(reply.id(), owner).content()).containsEntry("content", "图书馆有参考书");
        replyReport.punish(reply.id(), admin, "违规");
        assertThat(posts.detail(postId, owner, false).post().pinnedReplyId()).isNull();
        assertThat(posts.detail(postId, owner, false).post().replyCount()).isZero();
        long reportId = reports.submit(peer, new CreateReport(ReportTarget.POST, postId, "核对", "请核对原文")).id();
        posts.updatePost(owner, postId, new UpdatePostRequest("求助", "更新内容", List.of("校园生活"), null));
        assertThat(reports.get(reportId).getEvidenceSnapshot())
                .containsEntry("title", "求助").containsEntry("tags", List.of("课程交流"));
        assertThat(postReport.snapshot(postId, peer).content()).containsEntry("tags", List.of("校园生活"));
        postReport.punish(postId, admin, "违规");
        assertRejected(ErrorCode.POST_NOT_FOUND, () -> posts.detail(postId, peer, false));
        assertThat(posts.detail(postId, owner, false).post().status()).isEqualTo(PostStatus.HIDDEN);
    }
}
