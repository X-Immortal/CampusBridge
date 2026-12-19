package com.campusbridge.community;

import com.campusbridge.account.enums.UserRole;
import com.campusbridge.account.security.JwtTokenIssuer;
import com.campusbridge.integration.AuthenticatedSessionFixture;
import com.campusbridge.integration.TestCaller;
import com.campusbridge.common.error.BusinessException;
import com.campusbridge.common.error.ErrorCode;
import com.campusbridge.common.enums.NotificationType;
import com.campusbridge.common.event.ContentReviewRequested;
import com.campusbridge.common.event.NotificationRequested;
import com.campusbridge.common.spi.ReportTarget;
import com.campusbridge.community.dto.request.CreatePostRequest;
import com.campusbridge.community.dto.request.CreateReplyRequest;
import com.campusbridge.community.dto.request.UpdatePostRequest;
import com.campusbridge.community.enums.PostStatus;
import com.campusbridge.community.service.InteractionService;
import com.campusbridge.community.service.PostService;
import com.campusbridge.community.service.ReplyService;
import com.campusbridge.community.spi.PostReportHandler;
import com.campusbridge.community.spi.ReplyReportHandler;
import com.campusbridge.file.dto.view.FileView;
import com.campusbridge.governance.dto.request.CreateReport;
import com.campusbridge.governance.enums.TicketStatus;
import com.campusbridge.governance.service.ReportDecisionService;
import com.campusbridge.governance.service.ReviewTicketService;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mybatis.spring.SqlSessionTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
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
    @Autowired private SqlSessionTemplate sql;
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
        assertThatThrownBy(() -> replies.createReply(peer, id, reply)).isInstanceOf(BusinessException.class);

        posts.updatePost(owner, id, edit);
        tickets.decide(pendingTicket(id), admin, false, "请修改");
        var revised = posts.updatePost(owner, id, new UpdatePostRequest("资料", "已更新", List.of(), null));
        assertThat(revised.status()).isEqualTo(PostStatus.CLOSED);
        assertThatThrownBy(() -> replies.createReply(peer, id, reply)).isInstanceOf(BusinessException.class);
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
        assertThatThrownBy(() -> posts.detail(pending.id(), peer, false)).isInstanceOf(BusinessException.class);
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
        assertThatThrownBy(() -> posts.detail(pending.id(), owner, false)).isInstanceOf(BusinessException.class);
        assertThat(posts.detail(pending.id(), asCaller(admin, UserRole.ADMIN, false), true).post().status())
                .isEqualTo(PostStatus.DELETED);
    }

    @Test
    void tagsNormalizeAndFilterPublicRepliedAndMarkedPostsAndContent() throws Exception {
        String ownerToken = "Bearer " + tokens.issueAccessToken(owner, UserRole.USER, false, SESSION);
        String peerToken = "Bearer " + tokens.issueAccessToken(peer, UserRole.USER, false, SESSION);
        mvc.perform(post("/posts").header("Authorization", ownerToken)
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
        mvc.perform(get("/posts").param("tag", " 自习 "))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.total").value(1))
                .andExpect(jsonPath("$.data.items[0].id").value(postId));
        mvc.perform(get("/posts/replied").param("tag", "校园活动").header("Authorization", peerToken))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.items[0].post.id").value(postId));
        jdbc.update("INSERT INTO post_interactions(user_id,target_type,target_id,type) VALUES(?,'POST',?,'LIKE')",
                peer, postId);
        mvc.perform(get("/posts/marked").param("tag", "自习").header("Authorization", peerToken))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data[0].id").value(postId))
                .andExpect(jsonPath("$.data[0].viewerLiked").value(true))
                .andExpect(jsonPath("$.data[0].viewerMarked").value(true));
        mvc.perform(get("/users/" + owner + "/posts").header("Authorization", peerToken))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.items[0].viewerMarked").value(true))
                .andExpect(jsonPath("$.data.items[0].viewerLiked").value(true));
        mvc.perform(get("/users/" + owner + "/posts").header("Authorization", ownerToken))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.items[0].viewerMarked").value(false))
                .andExpect(jsonPath("$.data.items[0].viewerLiked").value(false));
        mvc.perform(get("/content").param("tag", "自习"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.total").value(1))
                .andExpect(jsonPath("$.data.items[0].sourceId").value(postId))
                .andExpect(jsonPath("$.data.items[0].tags.length()").value(2))
                .andExpect(jsonPath("$.data.items[0].category").doesNotHaveJsonPath());
        mvc.perform(get("/content").param("tag", "自习").param("itemTypes", "TASK"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.total").value(0));
        mvc.perform(get("/posts/tags/recommended"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[?(@ == '仅待审')]").isEmpty());

        mvc.perform(put("/posts/" + postId).header("Authorization", ownerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":"公开测试帖子","content":"活动信息","tags":[]}
                                """))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.tags").isEmpty());
        mvc.perform(get("/content").param("tag", "自习"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.total").value(0));
    }

    @Test
    void homepageAndOwnerPostListsApplyTheirOwnVisibilityAndFilters() throws Exception {
        var published = posts.createPost(owner, new CreatePostRequest("课程资料", "活动信息", List.of("资料")));
        var closed = posts.createPost(owner, new CreatePostRequest("图书交接", "活动信息", List.of("资料")));
        posts.closePost(owner, closed.id());
        var pending = posts.createPost(owner, new CreatePostRequest("课程提醒", "活动签到", List.of("资料")));
        var deleted = posts.createPost(owner, new CreatePostRequest("课程公示", "活动信息", List.of("资料")));
        posts.deletePost(owner, deleted.id());

        mvc.perform(get("/users/" + owner + "/posts").param("tag", "资料"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.total").value(2));
        mvc.perform(get("/users/" + owner + "/posts").param("keyword", "课程"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.items[0].id").value(published.id()))
                .andExpect(jsonPath("$.data.total").value(1));
        mvc.perform(get("/users/999999999/posts")).andExpect(status().isNotFound());
        mvc.perform(get("/users/me/posts")).andExpect(status().isUnauthorized());
        mvc.perform(get("/users/me/posts").header("Authorization", bearer(owner, UserRole.USER)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.total").value(3));
        mvc.perform(get("/users/me/posts").header("Authorization", bearer(owner, UserRole.USER))
                        .param("status", "PENDING_REVIEW"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.total").value(1))
                .andExpect(jsonPath("$.data.items[0].id").value(pending.id()));
    }

    @Test
    void myRepliesIncludeTheDirectCommentAndSearchOnlyMyVisibleRepliesAndThePost() throws Exception {
        jdbc.update("INSERT INTO user_profiles(user_id,nickname) VALUES (?, '林同学'), (?, '陈同学')", owner, peer);
        long postId = posts.createPost(owner, new CreatePostRequest("自习室", "座位分布", List.of()),
                List.of(postImage())).id();
        long root = replies.createReply(owner, postId, new CreateReplyRequest(null, "靠窗那排有电吗")).id();
        long parent = replies.createReply(owner, postId, new CreateReplyRequest(root, "第二排的插座有电")).id();
        long older = replies.createReply(peer, postId, new CreateReplyRequest(parent, "我带台灯试试")).id();
        long newer = replies.createReply(peer, postId, new CreateReplyRequest(root, "我也去看看")).id();
        posts.closePost(owner, postId);

        String token = bearer(peer, UserRole.USER);
        mvc.perform(get("/posts/replied").param("keyword", "台灯").header("Authorization", token))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.total").value(1))
                .andExpect(jsonPath("$.data.items[0].post.authorName").value("林同学"))
                .andExpect(jsonPath("$.data.items[0].post.content").value("座位分布"))
                .andExpect(jsonPath("$.data.items[0].post.coverUrl").isNotEmpty())
                .andExpect(jsonPath("$.data.items[0].replyTotal").value(2))
                .andExpect(jsonPath("$.data.items[0].replies[0].id").value(newer))
                .andExpect(jsonPath("$.data.items[0].replies[0].parentContentPreview").value("靠窗那排有电吗"))
                .andExpect(jsonPath("$.data.items[0].replies[1].id").value(older))
                .andExpect(jsonPath("$.data.items[0].replies[1].parentAuthorName").value("林同学"))
                .andExpect(jsonPath("$.data.items[0].replies[1].parentContentPreview").value("第二排的插座有电"));
        mvc.perform(get("/posts/replied").param("keyword", "插座").header("Authorization", token))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.total").value(0));

        replies.deleteReply(owner, postId, parent);
        mvc.perform(get("/posts/replied").param("keyword", "座位").header("Authorization", token))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.items[0].replyTotal").value(2))
                .andExpect(jsonPath("$.data.items[0].replies[1].parentAuthorName").isEmpty())
                .andExpect(jsonPath("$.data.items[0].replies[1].parentContentPreview").doesNotHaveJsonPath());
        replyReport.punish(root, admin, "违规");
        mvc.perform(get("/posts/replied").param("keyword", "台灯").header("Authorization", token))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.total").value(0));
    }

    @Test
    void threadedRepliesKeepDirectParentAndFoldWhenTheRootIsDeleted() throws Exception {
        jdbc.update("INSERT INTO user_profiles(user_id,nickname) VALUES (?, '楼主'), (?, '同学')", owner, peer);
        long postId = posts.createPost(owner, new CreatePostRequest("求助", "课程资料", List.of())).id();
        long root = replies.createReply(peer, postId, new CreateReplyRequest(null, "一级回复")).id();
        long first = replies.createReply(owner, postId, new CreateReplyRequest(root, "第一条")).id();
        var second = replies.createReply(peer, postId, new CreateReplyRequest(first, "第二条"));
        replies.createReply(owner, postId, new CreateReplyRequest(root, "第三条"));
        replies.createReply(peer, postId, new CreateReplyRequest(root, "第四条"));
        assertThat(second.rootReplyId()).isEqualTo(root);
        assertThat(second.parentReplyId()).isEqualTo(first);
        assertThat(second.parentAuthorName()).isEqualTo("楼主");

        String path = "/posts/" + postId + "/replies";
        interactions.likeReply(owner, postId, second.id());
        mvc.perform(get(path).header("Authorization", bearer(owner, UserRole.USER)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.total").value(1))
                .andExpect(jsonPath("$.data.items[0].childCount").value(4))
                .andExpect(jsonPath("$.data.items[0].childPreview.length()").value(3))
                .andExpect(jsonPath("$.data.items[0].childPreview[1].likedByCurrentUser").value(true));
        mvc.perform(get(path + "/" + root + "/children").param("page", "2").param("size", "1"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.total").value(4))
                .andExpect(jsonPath("$.data.items[0].parentAuthorName").value("楼主"))
                .andExpect(jsonPath("$.data.items[0].likedByCurrentUser").value(false));

        assertThatThrownBy(() -> interactions.pinReply(owner, postId, first))
                .isInstanceOf(BusinessException.class);
        String ownerToken = bearer(owner, UserRole.USER);
        String unpinPath = "/posts/" + postId + "/pin";
        mvc.perform(delete(unpinPath).header("Authorization", ownerToken)).andExpect(status().isNoContent());
        mvc.perform(post(path + "/" + root + "/pin").header("Authorization", ownerToken))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.pinnedReplyId").value(root));
        mvc.perform(post(path + "/" + root + "/pin").header("Authorization", ownerToken))
                .andExpect(status().isOk());
        assertThat(events.stream(NotificationRequested.class)
                .filter(event -> event.type() == NotificationType.REPLY_PINNED)).hasSize(1);
        mvc.perform(delete(path + "/" + root).header("Authorization", ownerToken))
                .andExpect(status().isForbidden());
        mvc.perform(delete(path + "/" + root).header("Authorization", bearer(peer, UserRole.USER)))
                .andExpect(status().isNoContent());
        mvc.perform(get(path + "/" + root + "/children")).andExpect(status().isNotFound());
        mvc.perform(get(path)).andExpect(status().isOk()).andExpect(jsonPath("$.data.total").value(0));
        assertThat(posts.detail(postId, null, false).pinnedReplyId()).isNull();
        assertThat(posts.detail(postId, null, false).post().replyCount()).isZero();
        assertThatThrownBy(() -> interactions.likeReply(peer, postId, first)).isInstanceOfSatisfying(
                BusinessException.class,
                error -> assertThat(error.getErrorCode()).isEqualTo(ErrorCode.REPLY_NOT_FOUND));
        assertThatThrownBy(() -> replies.createReply(owner, postId, new CreateReplyRequest(first, "不可回复")))
                .isInstanceOf(BusinessException.class);

        var adminReplies = posts.listReplies(postId, asCaller(admin, UserRole.ADMIN, false), 1, 10, true);
        assertThat(adminReplies.total()).isEqualTo(5L);
        assertThat(adminReplies.items().get(2).parentAuthorName()).isEqualTo("楼主");
        replies.deleteReply(owner, postId, first);
        assertThat(posts.detail(postId, null, false).post().replyCount()).isZero();
    }

    @Test
    void imageRequiresBothCurrentAttachmentAndPostVisibility() {
        long id = posts.createPost(owner, new CreatePostRequest("配图", "课程信息", List.of()),
                List.of(postImage())).id();
        long other = posts.createPost(owner, new CreatePostRequest("其他帖子", "资料", List.of())).id();
        long image = posts.detail(id, null, false).images().get(0).id();
        assertThat(posts.readImage(id, image, null)).isNotNull();
        assertThatThrownBy(() -> posts.readImage(other, image, owner)).isInstanceOf(BusinessException.class);
        posts.updatePost(owner, id, new UpdatePostRequest("报名", "活动签到", List.of(), null));
        assertThatThrownBy(() -> posts.readImage(id, image, null)).isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> posts.readImage(id, image, peer)).isInstanceOf(BusinessException.class);
        assertThat(posts.readImage(id, image, owner)).isNotNull();
        assertThat(posts.readImage(id, image, asCaller(admin, UserRole.ADMIN, false))).isNotNull();
        tickets.decide(pendingTicket(id), admin, true, null);
        posts.updatePost(owner, id, new UpdatePostRequest("报名", "公开信息", List.of(), List.of()));
        assertThatThrownBy(() -> posts.readImage(id, image, owner)).isInstanceOf(BusinessException.class);
    }

    @Test
    void listedPostsExposeCoverImageAndImageCount() {
        long illustrated = posts.createPost(owner, new CreatePostRequest("求图", "两张图", List.of()),
                List.of(postImage(), postImage())).id();
        long plain = posts.createPost(owner, new CreatePostRequest("纯文字", "没有配图", List.of())).id();
        var firstFileId = posts.detail(illustrated, null, false).images().get(0).id();
        var byId = posts.listPosts(null, null, null, 1, 50).items().stream()
                .collect(java.util.stream.Collectors.toMap(view -> view.id(), view -> view));

        assertThat(byId.get(illustrated).imageCount()).isEqualTo(2);
        assertThat(byId.get(illustrated).coverUrl()).endsWith("/posts/" + illustrated + "/images/" + firstFileId);
        assertThat(byId.get(plain).imageCount()).isZero();
        assertThat(byId.get(plain).coverUrl()).isNull();
    }

    @Test
    void multipartPostEditCanExplicitlyClearImagesWithoutUploadingNewFiles() throws Exception {
        long postId = posts.createPost(owner, new CreatePostRequest("求助", "课程资料", List.of()),
                List.of(postImage())).id();
        byte[] data = """
                {"title":"课程资料更新","content":"新的内容","tags":["资料"],"keepFileIds":[]}
                """.getBytes(StandardCharsets.UTF_8);
        mvc.perform(multipart(HttpMethod.PUT, "/posts/" + postId)
                        .file(new MockMultipartFile("data", "", "application/json", data))
                        .header("Authorization", bearer(owner, UserRole.USER)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.title").value("课程资料更新"));
        assertThat(posts.detail(postId, null, false).images()).isEmpty();
    }

    @Test
    void multipartPostEditAppendsImagesWhenKeepFileIdsIsOmittedAndEnforcesTheTotalLimit() throws Exception {
        long postId = posts.createPost(owner, new CreatePostRequest("求助", "课程资料", List.of()),
                Collections.nCopies(8, postImage())).id();
        var previousIds = posts.detail(postId, null, false).images().stream().map(FileView::id).toList();
        byte[] data = """
                {"title":"课程资料更新","content":"新的内容","tags":["资料"]}
                """.getBytes(StandardCharsets.UTF_8);
        var edit = multipart(HttpMethod.PUT, "/posts/" + postId)
                .file(new MockMultipartFile("data", "", "application/json", data))
                .file(postImage())
                .header("Authorization", bearer(owner, UserRole.USER));
        mvc.perform(edit).andExpect(status().isOk());
        var nextIds = posts.detail(postId, null, false).images().stream().map(FileView::id).toList();
        assertThat(nextIds).hasSize(9).doesNotHaveDuplicates();
        assertThat(nextIds.subList(0, previousIds.size())).containsExactlyElementsOf(previousIds);
        mvc.perform(edit).andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_REQUEST"));
    }

    @ParameterizedTest
    @EnumSource(value = PostStatus.class, names = {"DELETED", "HIDDEN", "PENDING_REVIEW", "REJECTED"})
    void replyAuthorCannotDeleteFromAnInvisiblePost(PostStatus postStatus) throws Exception {
        long postId = posts.createPost(owner, new CreatePostRequest("求助", "课程资料", List.of())).id();
        long replyId = replies.createReply(peer, postId, new CreateReplyRequest(null, "图书馆有参考书")).id();
        jdbc.update("UPDATE posts SET status = ? WHERE id = ?", postStatus.name(), postId);

        mvc.perform(delete("/posts/" + postId + "/replies/" + replyId)
                        .header("Authorization", bearer(peer, UserRole.USER)))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("POST_NOT_FOUND"));
        assertThat(jdbc.queryForObject("SELECT status FROM replies WHERE id = ?", String.class, replyId))
                .isEqualTo("PUBLISHED");
        replyReport.punish(replyId, admin, "违规");
        assertThat(jdbc.queryForObject("SELECT status FROM replies WHERE id = ?", String.class, replyId))
                .isEqualTo("HIDDEN");
    }

    private MockMultipartFile postImage() {
        byte[] png = Base64.getDecoder().decode(
                "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8/x8AAwMCAO+aK1cAAAAASUVORK5CYII=");
        return new MockMultipartFile("files", "post.png", "image/png", png);
    }

    private String bearer(long userId, UserRole role) {
        return "Bearer " + tokens.issueAccessToken(userId, role, false, SESSION);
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
            interactions.pinReply(owner, postId, reply.id());
        });

        String path = "/posts/" + postId;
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
                .andExpect(jsonPath("$.data.pinnedReply.content").value("回复 51"));
        posts.deletePost(owner, postId);
        String archive = "/admin/posts/" + postId;
        String adminToken = "Bearer " + tokens.issueAccessToken(admin, UserRole.ADMIN, false, SESSION);
        String ownerToken = "Bearer " + tokens.issueAccessToken(owner, UserRole.USER, false, SESSION);
        mvc.perform(get(path).header("Authorization", ownerToken)).andExpect(status().isNotFound());
        mvc.perform(get(path + "/replies")).andExpect(status().isNotFound());
        mvc.perform(get(path + "/replies").header("Authorization", adminToken)).andExpect(status().isNotFound());
        mvc.perform(get(archive).header("Authorization", adminToken))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.post.status").value("DELETED"))
                .andExpect(jsonPath("$.data.replies").doesNotHaveJsonPath())
                .andExpect(jsonPath("$.data.pinnedReply.content").value("回复 51"));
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
    void guestCannotReadHiddenOrNestedReplyThroughAStalePin() {
        long post = posts.createPost(owner, new CreatePostRequest("课程求助", "课程资料", List.of())).id();
        var root = replies.createReply(peer, post, new CreateReplyRequest(null, "课程参考书"));
        var child = replies.createReply(owner, post, new CreateReplyRequest(root.id(), "谢谢"));
        interactions.pinReply(owner, post, root.id());
        assertThat(posts.detail(post, null, false).pinnedReply()).isNotNull();
        jdbc.update("UPDATE replies SET status='HIDDEN' WHERE id=?", root.id());
        sql.clearCache();
        var detail = posts.detail(post, null, false);
        assertThat(detail.pinnedReply()).isNull();
        assertThat(detail.post().pinnedReplyId()).isNull();
        jdbc.update("UPDATE posts SET pinned_reply_id=? WHERE id=?", child.id(), post);
        sql.clearCache();
        detail = posts.detail(post, null, false);
        assertThat(detail.pinnedReply()).isNull();
        assertThat(detail.post().pinnedReplyId()).isNull();
    }

    @Test
    void reportsCaptureContentAndHidingThePinnedReplyUpdatesPostCounters() {
        var post = posts.createPost(owner, new CreatePostRequest("求助", "课程资料", List.of("课程交流")));
        long postId = post.id();
        assertThatThrownBy(() -> replies.createReply(peer, postId, new CreateReplyRequest(null, "加我")))
                .isInstanceOf(BusinessException.class);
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
        assertThatThrownBy(() -> posts.detail(postId, peer, false)).isInstanceOf(BusinessException.class);
        assertThat(posts.detail(postId, owner, false).post().status()).isEqualTo(PostStatus.HIDDEN);
    }
}
