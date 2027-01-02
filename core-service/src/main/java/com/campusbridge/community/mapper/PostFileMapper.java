package com.campusbridge.community.mapper;

import java.util.UUID;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;
import java.util.List;

@Mapper
public interface PostFileMapper {
    @Insert("INSERT INTO post_files (post_id, file_id, sort_order) VALUES (#{postId}, #{fileId}, #{sortOrder})")
    int insert(UUID postId, UUID fileId, int sortOrder);

    @Delete("DELETE FROM post_files WHERE post_id = #{postId}")
    int deleteByPostId(UUID postId);

    @Select("SELECT file_id FROM post_files WHERE post_id = #{postId} ORDER BY sort_order")
    List<UUID> selectFileIds(UUID postId);
}
