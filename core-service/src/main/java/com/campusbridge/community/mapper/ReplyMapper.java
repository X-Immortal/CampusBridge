package com.campusbridge.community.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campusbridge.community.dto.view.ReplyLocation;
import com.campusbridge.community.dto.view.ReplyView;
import com.campusbridge.community.entity.Reply;
import com.campusbridge.community.enums.ReplyStatus;
import java.util.UUID;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;
import java.util.List;

@Mapper
public interface ReplyMapper extends BaseMapper<Reply> {

    @Select("SELECT * FROM replies WHERE id=#{id} FOR UPDATE")
    Reply lock(UUID id);

    @Update("UPDATE replies SET status=#{next} WHERE id=#{id} AND status='PUBLISHED'")
    int remove(UUID id, ReplyStatus next);

    @Select("SELECT COUNT(*) FROM replies WHERE post_id=#{postId} AND root_reply_id=#{rootId} "
            + "AND status='PUBLISHED' FOR UPDATE")
    long countPublishedChildren(UUID postId, UUID rootId);

    @Update("UPDATE replies SET like_count=like_count+#{delta} WHERE id=#{id} AND like_count+#{delta} >= 0")
    int adjustLikeCount(UUID id, int delta);

    ReplyLocation locate(UUID postId, UUID replyId);

    Page<ReplyView.Row> selectRoots(Page<ReplyView.Row> page, UUID postId, UUID viewer);

    Page<ReplyView.Row> selectArchive(Page<ReplyView.Row> page, UUID postId, UUID viewer);

    Page<ReplyView.Row> selectChildren(Page<ReplyView.Row> page, UUID postId, UUID rootId, UUID viewer);

    List<ReplyView.Row> selectChildPreviews(UUID postId, List<UUID> rootIds, UUID viewer);

    List<ChildCount> selectChildCounts(UUID postId, List<UUID> rootIds);

    ReplyView.Row selectReply(UUID postId, UUID replyId, UUID viewer);

    record ChildCount(UUID rootReplyId, long childCount) {
    }

    List<ReplyView.Row> selectByAuthorAndPostIds(
            @Param("authorId") UUID authorId,
            @Param("postIds") List<UUID> postIds);

}
