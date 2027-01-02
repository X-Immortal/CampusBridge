package com.campusbridge.community.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campusbridge.community.dto.view.PostView;
import com.campusbridge.community.entity.Post;
import com.campusbridge.community.enums.PostInteractionType;
import com.campusbridge.community.enums.PostStatus;
import java.util.UUID;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import java.util.List;

@Mapper
public interface PostMapper extends BaseMapper<Post> {

    PostView.Row selectDetailById(UUID id);

    @Select("""
            SELECT p.author_id, p.status FROM posts p
            JOIN post_files f ON f.post_id = p.id
            WHERE p.id = #{postId} AND f.file_id = #{fileId}
            """)
    Post selectImageOwner(UUID postId, UUID fileId);

    @Select("SELECT * FROM posts WHERE id=#{id} FOR UPDATE")
    Post lock(UUID id);

    @Update("UPDATE posts SET status=#{next} WHERE id=#{id} AND status=#{expected}")
    int transition(UUID id, PostStatus expected, PostStatus next);

    @Update("""
            UPDATE posts SET comments_closed = #{closed}
            WHERE id = #{id} AND status = 'PUBLISHED' AND comments_closed <> #{closed}
            """)
    int setCommentsClosed(UUID id, boolean closed);

    @Update("""
            UPDATE posts SET reply_count=reply_count-#{visibleCount},
              pinned_reply_id=CASE WHEN pinned_reply_id=#{replyId} THEN NULL ELSE pinned_reply_id END
            WHERE id=#{id} AND reply_count >= #{visibleCount}
            """)
    int removeVisibleReplies(UUID id, UUID replyId, long visibleCount);

    Page<PostView.Row> selectWithFilters(
            Page<PostView.Row> page,
            @Param("tag") String tag,
            @Param("status") PostStatus status,
            @Param("keyword") String keyword);

    Page<PostView.Row> selectByAuthor(Page<PostView.Row> page, UUID userId, UUID viewer, boolean publicOnly,
                                  String tag, PostStatus status, String keyword);

    Page<PostView.Row> selectRepliedByUser(
            Page<PostView.Row> page,
            @Param("userId") UUID userId,
            @Param("tag") String tag,
            @Param("status") PostStatus status,
            @Param("keyword") String keyword);

    default int updateContent(Post entity, PostStatus expectedStatus) {
        return update(null, Wrappers.<Post>lambdaUpdate()
                .set(Post::getTitle, entity.getTitle())
                .set(Post::getContent, entity.getContent())
                .set(Post::getStatus, entity.getStatus())
                .set(Post::getUpdatedAt, entity.getUpdatedAt())
                .eq(Post::getId, entity.getId())
                .eq(Post::getAuthorId, entity.getAuthorId())
                .eq(Post::getStatus, expectedStatus));
    }

    default int incrementReplyCount(UUID id) {
        return update(null, Wrappers.<Post>lambdaUpdate()
                .setIncrBy(Post::getReplyCount, 1)
                .eq(Post::getId, id)
                .eq(Post::getStatus, PostStatus.PUBLISHED)
                .eq(Post::isCommentsClosed, false));
    }

    int adjustInteractionCount(@Param("id") UUID id, @Param("type") PostInteractionType type,
            @Param("delta") int delta);

    default int updatePinnedReply(UUID id, UUID replyId) {
        return update(null, Wrappers.<Post>lambdaUpdate()
                .set(Post::getPinnedReplyId, replyId)
                .eq(Post::getId, id)
                .eq(Post::getStatus, PostStatus.PUBLISHED));
    }

    default int markDeletedById(UUID id) {
        return update(null, Wrappers.<Post>lambdaUpdate()
                .set(Post::getStatus, PostStatus.DELETED)
                .setSql("updated_at = CURRENT_TIMESTAMP")
                .eq(Post::getId, id)
                .ne(Post::getStatus, PostStatus.DELETED));
    }

    List<PostView.Row> selectHotPosts(@Param("size") Integer size);

    List<PostView.Row> selectMarkedByUser(@Param("viewer") UUID viewer, @Param("tag") String tag);

    List<PostView.Row> selectRecentPublishedPosts(@Param("limit") int limit);
}
