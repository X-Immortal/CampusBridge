package com.campusbridge.community;

import com.campusbridge.account.enums.UserRole;
import com.campusbridge.community.dto.request.CreatePostRequest;
import com.campusbridge.community.dto.request.CreateReplyRequest;
import com.campusbridge.community.service.ReplyService;
import com.campusbridge.community.spi.ReplyReportHandler;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;

import static com.campusbridge.support.TestIds.newId;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class PostDiscoveryMySqlTest extends CommunityMySqlSupport {
    @Autowired private ReplyService replies;
    @Autowired private ReplyReportHandler replyReport;

    @Test
    void tagsNormalizeAndFilterPublicRepliedAndMarkedPostsAndContent() throws Exception {
        String ownerToken = bearer(owner, UserRole.USER);
        String peerToken = bearer(peer, UserRole.USER);
        mvc.perform(post("/posts").header("Authorization", ownerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":"公开测试帖子","content":"活动信息","tags":[" 自习 ","校园活动","自习"]}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.tags.length()").value(2))
                .andExpect(jsonPath("$.data.category").doesNotHaveJsonPath());
        UUID postId = jdbc.queryForObject("SELECT id FROM posts WHERE author_id=?", UUID.class, owner);
        replies.createReply(peer, postId, new CreateReplyRequest(null, "收到"));
        jdbc.update("INSERT INTO post_interactions(id,user_id,target_type,target_id,type) VALUES(?,?,'POST',?,'MARK')",
                newId(), peer, postId);
        posts.createPost(owner, new CreatePostRequest("待审内容", "活动签到", List.of("自习", "仅待审")));
        mvc.perform(get("/posts").param("tag", " 自习 "))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.total").value(1))
                .andExpect(jsonPath("$.data.items[0].id").value(postId.toString()));
        mvc.perform(get("/posts/replied").param("tag", "校园活动").header("Authorization", peerToken))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.items[0].post.id").value(postId.toString()));
        jdbc.update("INSERT INTO post_interactions(id,user_id,target_type,target_id,type) VALUES(?,?,'POST',?,'LIKE')",
                newId(), peer, postId);
        mvc.perform(get("/posts/marked").param("tag", "自习").header("Authorization", peerToken))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data[0].id").value(postId.toString()))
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
                .andExpect(jsonPath("$.data.items[0].sourceId").value(postId.toString()))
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
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.items[0].id").value(published.id().toString()))
                .andExpect(jsonPath("$.data.total").value(1));
        mvc.perform(get("/users/01950000-0000-7000-8000-00003b9ac9ff/posts")).andExpect(status().isNotFound());
        mvc.perform(get("/users/me/posts")).andExpect(status().isUnauthorized());
        mvc.perform(get("/users/me/posts").header("Authorization", bearer(owner, UserRole.USER)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.total").value(3));
        mvc.perform(get("/users/me/posts").header("Authorization", bearer(owner, UserRole.USER))
                        .param("status", "PENDING_REVIEW"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.total").value(1))
                .andExpect(jsonPath("$.data.items[0].id").value(pending.id().toString()));
    }

    @Test
    void myRepliesIncludeTheDirectCommentAndSearchOnlyMyVisibleRepliesAndThePost() throws Exception {
        jdbc.update("INSERT INTO user_profiles(id,user_id,nickname) VALUES (?,?, '林同学'), (?,?, '陈同学')",
                newId(), owner, newId(), peer);
        UUID postId = posts.createPost(owner, new CreatePostRequest("自习室", "座位分布", List.of()),
                List.of(postImage())).id();
        UUID root = replies.createReply(owner, postId, new CreateReplyRequest(null, "靠窗那排有电吗")).id();
        UUID parent = replies.createReply(owner, postId, new CreateReplyRequest(root, "第二排的插座有电")).id();
        UUID older = replies.createReply(peer, postId, new CreateReplyRequest(parent, "我带台灯试试")).id();
        UUID newer = replies.createReply(peer, postId, new CreateReplyRequest(root, "我也去看看")).id();
        posts.closePost(owner, postId);

        String token = bearer(peer, UserRole.USER);
        mvc.perform(get("/posts/replied").param("keyword", "台灯").header("Authorization", token))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.total").value(1))
                .andExpect(jsonPath("$.data.items[0].post.authorName").value("林同学"))
                .andExpect(jsonPath("$.data.items[0].post.content").value("座位分布"))
                .andExpect(jsonPath("$.data.items[0].post.coverUrl").isNotEmpty())
                .andExpect(jsonPath("$.data.items[0].replyTotal").value(2))
                .andExpect(jsonPath("$.data.items[0].replies[0].id").value(newer.toString()))
                .andExpect(jsonPath("$.data.items[0].replies[0].parentContentPreview").value("靠窗那排有电吗"))
                .andExpect(jsonPath("$.data.items[0].replies[1].id").value(older.toString()))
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
}
