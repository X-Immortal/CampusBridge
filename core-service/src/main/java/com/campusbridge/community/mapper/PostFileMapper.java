package com.campusbridge.community.mapper;

import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface PostFileMapper {
    @Insert("INSERT INTO post_files (post_id, file_id, sort_order) VALUES (#{postId}, #{fileId}, #{sortOrder})")
    int insert(Long postId, Long fileId, int sortOrder);

    @Delete("DELETE FROM post_files WHERE post_id = #{postId}")
    int deleteByPostId(Long postId);

    @Select("SELECT file_id FROM post_files WHERE post_id = #{postId} ORDER BY sort_order")
    List<Long> selectFileIds(Long postId);

    @Select("SELECT COUNT(*) FROM post_files WHERE post_id = #{postId} AND file_id = #{fileId}")
    int countByPostIdAndFileId(Long postId, Long fileId);
}
