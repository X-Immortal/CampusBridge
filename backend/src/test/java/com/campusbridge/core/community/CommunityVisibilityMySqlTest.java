package com.campusbridge.core.community;

import com.campusbridge.core.account.enums.UserRole;
import com.campusbridge.core.account.security.JwtTokenIssuer;
import com.campusbridge.core.integration.AuthenticatedSessionFixture;
import com.campusbridge.core.integration.TestCaller;
import com.campusbridge.core.common.BusinessException;
import com.campusbridge.core.common.event.ContentReviewRequested;
import com.campusbridge.core.common.spi.ReportTarget;
import com.campusbridge.core.community.dto.request.CreatePostRequest;
import com.campusbridge.core.community.dto.request.CreateReplyRequest;
import com.campusbridge.core.community.dto.request.UpdatePostRequest;
import com.campusbridge.core.community.enums.PostStatus;
import com.campusbridge.core.community.service.InteractionService;
import com.campusbridge.core.community.service.PostService;
import com.campusbridge.core.community.service.ReplyService;
import com.campusbridge.core.community.spi.PostReportHandler;
import com.campusbridge.core.community.spi.ReplyReportHandler;
import com.campusbridge.core.governance.dto.request.CreateReport;
import com.campusbridge.core.governance.enums.TicketStatus;
import com.campusbridge.core.governance.service.ReportDecisionService;
import com.campusbridge.core.governance.service.ReviewTicketService;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@RecordApplicationEvents
@Transactional
@EnabledIfEnvironmentVariable(named = "CAMPUSBRIDGE_TEST_MYSQL_URL", matches = ".+")
class CommunityVisibilityMySqlTest extends AuthenticatedSessionFixture implements TestCaller {
    @Autowired private PostService posts;
    @Autowired private ReplyService replies;
    @Autowired private InteractionService interactions;
    @Autowired private ReviewTicketService tickets;
    @Autowired private PostReportHandler postReport;
    @Autowired private ReportDecisionService reports;
    @Autowired private ReplyReportHandler replyReport;
    @Autowired private ApplicationEvents events;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private MockMvc mvc;
    @Autowired private JwtTokenIssuer tokens;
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
    void authorCanCloseAndReopenWithoutChangingThePostContent() {
        var created = posts.createPost(owner, new CreatePostRequest("求助", "课程资料", List.of("课程交流")));
        long postId = created.id();

        assertThatThrownBy(() -> posts.closePost(peer, postId)).isInstanceOf(BusinessException.class);
        assertThat(posts.closePost(owner, postId).status()).isEqualTo(PostStatus.CLOSED);
        assertThat(posts.detail(postId, null, false).post().content()).isEqualTo(created.content());
        assertThatThrownBy(() -> posts.reopenPost(peer, postId)).isInstanceOf(BusinessException.class);

        var reopened = posts.reopenPost(owner, postId);
        assertThat(reopened.status()).isEqualTo(PostStatus.PUBLISHED);
        assertThat(reopened.title()).isEqualTo(created.title());
        assertThat(reopened.content()).isEqualTo(created.content());
    }

    @Test
    void reviewSnapshotPrecedesApprovalAndRejectedPostsCanBeResubmitted() {
        var pending = posts.createPost(owner, new CreatePostRequest("操作", "活动安排", List.of(" 签到 ")));
        assertThat(pending.status()).isEqualTo(PostStatus.PENDING_REVIEW);
        assertThat(events.stream(ContentReviewRequested.class)).singleElement().satisfies(event -> {
            assertThat(event.targetId()).isEqualTo(pending.id());
            assertThat(event.textSnapshot()).containsEntry("content", "活动安排").containsEntry("tags", List.of("签到"));
        });
        assertThatThrownBy(() -> posts.detail(pending.id(), peer, false)).isInstanceOf(BusinessException.class);
        assertThat(posts.detail(pending.id(), asCaller(admin, UserRole.ADMIN, false), false).post().status())
                .isEqualTo(PostStatus.PENDING_REVIEW);
        long firstTicket = pendingTicket(pending.id());
        assertThat(tickets.get(firstTicket).getTextSnapshot()).containsEntry("tags", List.of("签到"));
        assertThat(tickets.decide(firstTicket, admin, false, "需要修改").getStatus()).isEqualTo(TicketStatus.REJECTED);
        var updated = posts.updatePost(owner, pending.id(), new UpdatePostRequest("标题", "已按规则修改", List.of()));
        assertThat(updated.status()).isEqualTo(PostStatus.PUBLISHED);
        assertThat(updated.tags()).isEmpty();
        updated = posts.updatePost(owner, pending.id(), new UpdatePostRequest("标题", "代取证相关讨论", List.of("讨论")));
        assertThat(updated.status()).isEqualTo(PostStatus.PENDING_REVIEW);
        long nextTicket = pendingTicket(pending.id());
        assertThat(nextTicket).isNotEqualTo(firstTicket);
        assertThat(tickets.decide(nextTicket, admin, true, null).getStatus()).isEqualTo(TicketStatus.APPROVED);
        posts.deletePost(owner, pending.id());
        assertThatThrownBy(() -> posts.detail(pending.id(), owner, false)).isInstanceOf(BusinessException.class);
        assertThat(posts.detail(pending.id(), asCaller(admin, UserRole.ADMIN, false), true).post().status())
                .isEqualTo(PostStatus.DELETED);
    }

    @Test
    void tagsNormalizeAndFilterPublicRepliedAndMarkedPostsAndContent() throws Exception {
        String ownerToken = "Bearer " + tokens.issueAccessToken(owner, UserRole.USER, false, SESSION);
        String peerToken = "Bearer " + tokens.issueAccessToken(peer, UserRole.USER, false, SESSION);
        mvc.perform(post("/api/v1/posts").header("Authorization", ownerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":"公开测试帖子","content":"活动信息","tags":[" 自习 ","校园活动","自习"]}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.tags.length()").value(2))
                .andExpect(jsonPath("$.data.category").doesNotHaveJsonPath());
        long postId = jdbc.queryForObject("SELECT id FROM posts WHERE author_id=?", Long.class, owner);
        replies.createReply(peer, postId, new CreateReplyRequest(null, "收到"));
        jdbc.update("INSERT INTO post_interactions(user_id,target_type,target_id,type) VALUES(?,'POST',?,'MARK')",
                peer, postId);
        posts.createPost(owner, new CreatePostRequest("待审内容", "活动签到", List.of("自习", "仅待审")));
        mvc.perform(get("/api/v1/posts").param("tag", " 自习 "))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.total").value(1))
                .andExpect(jsonPath("$.data.items[0].id").value(postId));
        mvc.perform(get("/api/v1/posts/replied").param("tag", "校园活动").header("Authorization", peerToken))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.items[0].post.id").value(postId));
        mvc.perform(get("/api/v1/posts/marked").param("tag", "自习").header("Authorization", peerToken))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data[0].id").value(postId));
        mvc.perform(get("/api/v1/content").param("tag", "自习"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.total").value(1))
                .andExpect(jsonPath("$.data.items[0].sourceId").value(postId))
                .andExpect(jsonPath("$.data.items[0].tags.length()").value(2))
                .andExpect(jsonPath("$.data.items[0].category").doesNotHaveJsonPath());
        mvc.perform(get("/api/v1/content").param("tag", "自习").param("itemTypes", "TASK"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.total").value(0));
        mvc.perform(get("/api/v1/posts/tags/recommended"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[?(@ == '仅待审')]").isEmpty());

        mvc.perform(put("/api/v1/posts/" + postId).header("Authorization", ownerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":"公开测试帖子","content":"活动信息","tags":[]}
                                """))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.tags").isEmpty());
        mvc.perform(get("/api/v1/content").param("tag", "自习"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.total").value(0));
    }

    private long pendingTicket(long postId) {
        return jdbc.queryForObject("""
                SELECT id FROM content_review_tickets
                 WHERE target_type='POST' AND target_id=? AND status='PENDING'
                """, Long.class, postId);
    }

    @Test
    void detailAndReplyPaginationWorkForPublicAndDeletedPosts() throws Exception {
        var post = posts.createPost(owner, new CreatePostRequest("求助", "课程资料", List.of("课程交流")));
        long postId = post.id();
        for (int number = 1; number <= 51; number++) {
            replies.createReply(peer, postId, new CreateReplyRequest(null, "回复 " + number));
        }
        var page = posts.listReplies(postId, null, 2, 50, false);
        assertThat(page.items()).singleElement().satisfies(reply -> {
            assertThat(reply.content()).isEqualTo("回复 51");
            interactions.acceptReply(owner, postId, reply.id());
        });

        String path = "/api/v1/posts/" + postId;
        mvc.perform(get(path + "/replies").param("page", "1").param("size", "50"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(51))
                .andExpect(jsonPath("$.data.items.length()").value(50))
                .andExpect(jsonPath("$.data.items[49].content").value("回复 50"));
        mvc.perform(get(path + "/replies").param("page", "2").param("size", "50"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items.length()").value(1))
                .andExpect(jsonPath("$.data.items[0].content").value("回复 51"));
        mvc.perform(get(path))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.replies").doesNotHaveJsonPath())
                .andExpect(jsonPath("$.data.acceptedReply.content").value("回复 51"));
        posts.deletePost(owner, postId);
        String archive = "/api/v1/admin/posts/" + postId;
        String adminToken = "Bearer " + tokens.issueAccessToken(admin, UserRole.ADMIN, false, SESSION);
        String ownerToken = "Bearer " + tokens.issueAccessToken(owner, UserRole.USER, false, SESSION);
        mvc.perform(get(path).header("Authorization", ownerToken)).andExpect(status().isNotFound());
        mvc.perform(get(path + "/replies")).andExpect(status().isNotFound());
        mvc.perform(get(path + "/replies").header("Authorization", adminToken)).andExpect(status().isNotFound());
        mvc.perform(get(archive).header("Authorization", adminToken))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.post.status").value("DELETED"))
                .andExpect(jsonPath("$.data.replies").doesNotHaveJsonPath())
                .andExpect(jsonPath("$.data.acceptedReply.content").value("回复 51"));
        mvc.perform(get(archive + "/replies").header("Authorization", ownerToken)).andExpect(status().isForbidden());
        mvc.perform(get(archive + "/replies").param("page", "0").header("Authorization", adminToken))
                .andExpect(status().isBadRequest());
        mvc.perform(get(archive + "/replies").param("page", "2").param("size", "50")
                        .header("Authorization", adminToken))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.total").value(51))
                .andExpect(jsonPath("$.data.items.length()").value(1))
                .andExpect(jsonPath("$.data.items[0].content").value("回复 51"));
    }

    @Test
    void reportsCaptureContentAndHidingTheAcceptedReplyUpdatesPostCounters() {
        var post = posts.createPost(owner, new CreatePostRequest("求助", "课程资料", List.of("课程交流")));
        long postId = post.id();
        assertThatThrownBy(() -> replies.createReply(peer, postId, new CreateReplyRequest(null, "加我")))
                .isInstanceOf(BusinessException.class);
        var reply = replies.createReply(peer, postId, new CreateReplyRequest(null, "图书馆有参考书"));
        interactions.acceptReply(owner, postId, reply.id());
        assertThat(replyReport.snapshot(reply.id(), owner).content()).containsEntry("content", "图书馆有参考书");
        replyReport.punish(reply.id(), admin, "违规");
        assertThat(posts.detail(postId, owner, false).post().acceptedReplyId()).isNull();
        assertThat(posts.detail(postId, owner, false).post().replyCount()).isZero();
        long reportId = reports.submit(peer, new CreateReport(ReportTarget.POST, postId, "核对", "请核对原文")).id();
        posts.updatePost(owner, postId, new UpdatePostRequest("求助", "更新内容", List.of("校园生活")));
        assertThat(reports.get(reportId).getEvidenceSnapshot())
                .containsEntry("title", "求助").containsEntry("tags", List.of("课程交流"));
        assertThat(postReport.snapshot(postId, peer).content()).containsEntry("tags", List.of("校园生活"));
        postReport.punish(postId, admin, "违规");
        assertThatThrownBy(() -> posts.detail(postId, peer, false)).isInstanceOf(BusinessException.class);
        assertThat(posts.detail(postId, owner, false).post().status()).isEqualTo(PostStatus.HIDDEN);
    }
}
