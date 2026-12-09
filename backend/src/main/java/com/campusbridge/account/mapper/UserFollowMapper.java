package com.campusbridge.account.mapper;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campusbridge.account.dto.view.UserFollowSummary;
import com.campusbridge.account.dto.view.UserFollowView;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface UserFollowMapper {
    @Insert("INSERT INTO user_follows (follower_id, followee_id) VALUES (#{follower}, #{followee})")
    int insert(long follower, long followee);

    @Delete("DELETE FROM user_follows WHERE follower_id = #{follower} AND followee_id = #{followee}")
    int delete(long follower, long followee);

    Page<UserFollowView.Row> selectConnections(Page<UserFollowView.Row> page, long userId, boolean following);

    UserFollowSummary selectSummary(long userId, Long viewer);
}
