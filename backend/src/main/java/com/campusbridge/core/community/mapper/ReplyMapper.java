package com.campusbridge.core.community.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campusbridge.core.community.dto.view.ReplyView;
import com.campusbridge.core.community.entity.Reply;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

import java.util.List;

@Mapper
public interface ReplyMapper extends BaseMapper<Reply> {

    @Update("UPDATE replies SET status='HIDDEN' WHERE id=#{id} AND status='PUBLISHED'")
    int hide(long id);

    Page<ReplyView> selectByPostId(Page<ReplyView> page, @Param("postId") Long postId);

    ReplyView selectPublishedReply(@Param("postId") long postId, @Param("replyId") long replyId);

    List<ReplyView> selectByAuthorAndPostIds(
            @Param("authorId") Long authorId,
            @Param("postIds") List<Long> postIds);

}
