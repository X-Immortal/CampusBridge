package com.campusbridge.core.community;

import com.campusbridge.core.common.BusinessException;
import com.campusbridge.core.common.event.ContentReviewRequested;
import com.campusbridge.core.community.dto.request.CreatePostRequest;
import com.campusbridge.core.community.dto.request.CreateReplyRequest;
import com.campusbridge.core.community.dto.request.UpdatePostRequest;
import com.campusbridge.core.community.enums.PostCategory;
import com.campusbridge.core.community.enums.PostStatus;
import com.campusbridge.core.community.service.InteractionService;
import com.campusbridge.core.community.service.PostService;
import com.campusbridge.core.community.service.ReplyService;
import com.campusbridge.core.community.spi.PostReportHandler;
import com.campusbridge.core.community.spi.ReplyReportHandler;
import com.campusbridge.core.governance.enums.TicketStatus;
import com.campusbridge.core.governance.service.ReviewTicketService;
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
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@ActiveProfiles("test")
@RecordApplicationEvents
@Transactional
@EnabledIfEnvironmentVariable(named = "CAMPUSBRIDGE_TEST_MYSQL_URL", matches = ".+")
class CommunityVisibilityMySqlTest {
    @Autowired private PostService posts;
    @Autowired private ReplyService replies;
    @Autowired private InteractionService interactions;
    @Autowired private ReviewTicketService tickets;
    @Autowired private PostReportHandler postReport;
    @Autowired private ReplyReportHandler replyReport;
    @Autowired private ApplicationEvents events;
    @Autowired private JdbcTemplate jdbc;
    private long owner;
    private long peer;
    private long admin;

    @DynamicPropertySource
    static void mysql(DynamicPropertyRegistry properties) {
        properties.add("spring.datasource.driver-class-name", () -> "com.mysql.cj.jdbc.Driver");
        properties.add("spring.datasource.url", () -> System.getenv("CAMPUSBRIDGE_TEST_MYSQL_URL"));
        properties.add("spring.datasource.username", () -> System.getenv("CAMPUSBRIDGE_TEST_MYSQL_USER"));
        properties.add("spring.datasource.password", () -> System.getenv("CAMPUSBRIDGE_TEST_MYSQL_PASSWORD"));
    }

    @BeforeEach
    void seed() {
        assertThat(jdbc.queryForObject("SELECT DATABASE()", String.class)).endsWith("_test");
        owner = user("USER");
        peer = user("USER");
        admin = user("ADMIN");
    }

    private long user(String role) {
        String email = UUID.randomUUID() + "@example.test";
        jdbc.update("INSERT INTO users(email,password_hash,role) VALUES(?,'unused',?)", email, role);
        return jdbc.queryForObject("SELECT id FROM users WHERE email=?", Long.class, email);
    }

    @Test
    void reviewSnapshotPrecedesApprovalAndRejectedPostsCanBeResubmitted() {
        var pending = posts.createPost(owner, new CreatePostRequest(PostCategory.INQUIRY_HELP, "操作", "签到怎么办"));
        assertThat(pending.getStatus()).isEqualTo(PostStatus.PENDING_REVIEW);
        assertThat(events.stream(ContentReviewRequested.class)).singleElement().satisfies(event -> {
            assertThat(event.targetId()).isEqualTo(pending.getId());
            assertThat(event.textSnapshot()).containsEntry("content", "签到怎么办");
        });
        assertThatThrownBy(() -> posts.getPostDetail(pending.getId(), peer)).isInstanceOf(BusinessException.class);
        assertThat(posts.getPostDetail(pending.getId(), admin).getPost().getStatus())
                .isEqualTo(PostStatus.PENDING_REVIEW);
        long firstTicket = pendingTicket(pending.getId());
        assertThat(tickets.decide(firstTicket, admin, false, "需要修改").getStatus()).isEqualTo(TicketStatus.REJECTED);
        var updated = posts.updatePost(owner, pending.getId(), new UpdatePostRequest("标题", "已按规则修改", null));
        assertThat(updated.getStatus()).isEqualTo(PostStatus.PUBLISHED);
        updated = posts.updatePost(owner, pending.getId(), new UpdatePostRequest("标题", "代取证相关讨论", null));
        assertThat(updated.getStatus()).isEqualTo(PostStatus.PENDING_REVIEW);
        long nextTicket = pendingTicket(pending.getId());
        assertThat(nextTicket).isNotEqualTo(firstTicket);
        assertThat(tickets.decide(nextTicket, admin, true, null).getStatus()).isEqualTo(TicketStatus.APPROVED);
        posts.deletePost(owner, pending.getId());
        assertThatThrownBy(() -> posts.getPostDetail(pending.getId(), owner)).isInstanceOf(BusinessException.class);
        assertThat(posts.getAdminDetail(pending.getId(), admin).getPost().getStatus()).isEqualTo(PostStatus.DELETED);
    }

    private long pendingTicket(long postId) {
        return jdbc.queryForObject("""
                SELECT id FROM content_review_tickets
                 WHERE target_type='POST' AND target_id=? AND status='PENDING'
                """, Long.class, postId);
    }

    @Test
    void reportsCaptureContentAndHidingTheAcceptedReplyUpdatesPostCounters() {
        var post = posts.createPost(owner, new CreatePostRequest(PostCategory.INQUIRY_HELP, "求助", "课程资料"));
        long postId = post.getId();
        assertThatThrownBy(() -> replies.createReply(peer, postId, new CreateReplyRequest(null, "加我")))
                .isInstanceOf(BusinessException.class);
        var reply = replies.createReply(peer, postId, new CreateReplyRequest(null, "图书馆有参考书"));
        interactions.acceptReply(owner, postId, reply.getId());
        assertThat(replyReport.snapshot(reply.getId(), owner).content()).containsEntry("content", "图书馆有参考书");
        replyReport.punish(reply.getId(), admin, "违规");
        assertThat(posts.getPostDetail(postId, owner).getPost().getAcceptedReplyId()).isNull();
        assertThat(posts.getPostDetail(postId, owner).getPost().getReplyCount()).isZero();
        assertThat(postReport.snapshot(postId, peer).content()).containsEntry("title", "求助");
        postReport.punish(postId, admin, "违规");
        assertThatThrownBy(() -> posts.getPostDetail(postId, peer)).isInstanceOf(BusinessException.class);
        assertThat(posts.getPostDetail(postId, owner).getPost().getStatus()).isEqualTo(PostStatus.HIDDEN);
    }
}
