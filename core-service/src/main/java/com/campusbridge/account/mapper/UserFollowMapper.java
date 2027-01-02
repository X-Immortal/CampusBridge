package com.campusbridge.account.mapper;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campusbridge.account.dto.view.UserFollowSummary;
import com.campusbridge.account.dto.view.UserFollowView;
import java.util.UUID;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface UserFollowMapper {
    @Insert("INSERT INTO user_follows (follower_id, followee_id) VALUES (#{follower}, #{followee})")
    int insert(UUID follower, UUID followee);

    @Delete("DELETE FROM user_follows WHERE follower_id = #{follower} AND followee_id = #{followee}")
    int delete(UUID follower, UUID followee);

    Page<UserFollowView.Row> selectConnections(Page<UserFollowView.Row> page, UUID userId, boolean following);

    UserFollowSummary selectSummary(UUID userId, UUID viewer);
}
