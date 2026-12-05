package com.campusbridge.core.community.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campusbridge.core.community.dto.view.PostView;
import com.campusbridge.core.community.entity.Post;
import com.campusbridge.core.community.enums.PostCategory;
import com.campusbridge.core.community.enums.PostInteractionType;
import com.campusbridge.core.community.enums.PostStatus;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;

@Mapper
public interface PostMapper extends BaseMapper<Post> {

    PostView selectDetailById(Long id);

    @Select("SELECT * FROM posts WHERE id=#{id} FOR UPDATE")
    Post lock(long id);

    @Select("SELECT EXISTS(SELECT 1 FROM users WHERE id=#{id} AND enabled=1 AND role='ADMIN')")
    boolean isAdmin(long id);

    @Update("UPDATE posts SET status=#{next} WHERE id=#{id} AND status=#{expected}")
    int transition(long id, PostStatus expected, PostStatus next);

    @Update("""
            UPDATE posts SET reply_count=GREATEST(0,reply_count-1),
              accepted_reply_id=CASE WHEN accepted_reply_id=#{replyId} THEN NULL ELSE accepted_reply_id END
            WHERE id=#{id}
            """)
    int hideReply(long id, long replyId);

    Page<PostView> selectWithFilters(
            Page<PostView> page,
            @Param("category") PostCategory category,
            @Param("status") PostStatus status,
            @Param("keyword") String keyword);

    Page<PostView> selectRepliedByUser(
            Page<PostView> page,
            @Param("userId") Long userId,
            @Param("category") PostCategory category,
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

    default int incrementReplyCount(Long id) {
        return update(null, Wrappers.<Post>lambdaUpdate()
                .setIncrBy(Post::getReplyCount, 1)
                .eq(Post::getId, id)
                .eq(Post::getStatus, PostStatus.PUBLISHED));
    }

    int adjustInteractionCount(@Param("id") Long id, @Param("type") PostInteractionType type,
            @Param("delta") int delta);

    default int updateAcceptedReply(Long id, Long replyId) {
        return update(null, Wrappers.<Post>lambdaUpdate()
                .set(Post::getAcceptedReplyId, replyId)
                .eq(Post::getId, id)
                .in(Post::getStatus, PostStatus.PUBLISHED, PostStatus.CLOSED));
    }

    default int markDeletedById(Long id) {
        return update(null, Wrappers.<Post>lambdaUpdate()
                .set(Post::getStatus, PostStatus.DELETED)
                .setSql("updated_at = CURRENT_TIMESTAMP")
                .eq(Post::getId, id)
                .ne(Post::getStatus, PostStatus.DELETED));
    }

    List<PostView> selectHotPosts(@Param("size") Integer size);

    List<PostView> selectPublishedByIds(@Param("ids") List<Long> ids);

    List<PostView> selectRecentPublishedPosts(@Param("limit") int limit);
}
