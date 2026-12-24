package com.campusbridge.community;

import com.campusbridge.account.enums.UserRole;
import com.campusbridge.common.enums.NotificationType;
import com.campusbridge.common.error.ErrorCode;
import com.campusbridge.common.event.NotificationRequested;
import com.campusbridge.community.dto.request.CreatePostRequest;
import com.campusbridge.community.dto.request.CreateReplyRequest;
import com.campusbridge.community.enums.PostStatus;
import com.campusbridge.community.service.InteractionService;
import com.campusbridge.community.service.ReplyService;
import com.campusbridge.community.spi.ReplyReportHandler;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mybatis.spring.SqlSessionTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.event.ApplicationEvents;

import static com.campusbridge.support.BusinessAssertions.assertRejected;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@EnabledIfEnvironmentVariable(named = "CAMPUSBRIDGE_TEST_MYSQL_URL", matches = ".+")
class ReplyVisibilityMySqlTest extends CommunityMySqlSupport {
    @Autowired private ReplyService replies;
    @Autowired private InteractionService interactions;
    @Autowired private ApplicationEvents events;
    @Autowired private ReplyReportHandler replyReport;
    @Autowired private SqlSessionTemplate sql;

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

        assertRejected(ErrorCode.INVALID_REQUEST, () -> interactions.pinReply(owner, postId, first));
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
        assertRejected(ErrorCode.REPLY_NOT_FOUND, () -> interactions.likeReply(peer, postId, first));
        assertRejected(ErrorCode.INVALID_REQUEST,
                () -> replies.createReply(owner, postId, new CreateReplyRequest(first, "不可回复")));

        var adminReplies = posts.listReplies(postId, asCaller(admin, UserRole.ADMIN, false), 1, 10, true);
        assertThat(adminReplies.total()).isEqualTo(5L);
        assertThat(adminReplies.items().get(2).parentAuthorName()).isEqualTo("楼主");
        replies.deleteReply(owner, postId, first);
        assertThat(posts.detail(postId, null, false).post().replyCount()).isZero();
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
        String adminToken = bearer(admin, UserRole.ADMIN);
        String ownerToken = bearer(owner, UserRole.USER);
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
}
