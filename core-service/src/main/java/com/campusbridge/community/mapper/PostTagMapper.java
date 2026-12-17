package com.campusbridge.community.mapper;

import java.util.List;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface PostTagMapper {
    @Insert("INSERT INTO post_tags(post_id, tag, slot) VALUES (#{postId}, #{tag}, #{slot})")
    int insert(long postId, String tag, int slot);

    @Delete("DELETE FROM post_tags WHERE post_id = #{postId}")
    int deleteByPostId(long postId);

    @Select("SELECT tag FROM post_tags WHERE post_id = #{postId} ORDER BY slot")
    List<String> selectByPostId(long postId);

    @Select("""
            SELECT pt.tag FROM post_tags pt JOIN posts p ON p.id = pt.post_id
            WHERE p.status = 'PUBLISHED' AND NOT p.comments_closed
            GROUP BY pt.tag ORDER BY COUNT(*) DESC, pt.tag LIMIT #{limit}
            """)
    List<String> selectPopularTags(int limit);
}
