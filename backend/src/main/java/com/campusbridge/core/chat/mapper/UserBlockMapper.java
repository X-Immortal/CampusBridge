package com.campusbridge.core.chat.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.campusbridge.core.chat.dto.view.UserBlockView;
import com.campusbridge.core.chat.entity.UserBlock;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Mapper;

import java.util.List;

@Mapper
public interface UserBlockMapper extends BaseMapper<UserBlock> {

    default int delete(Long blockerId, Long blockedId) {
        return delete(Wrappers.<UserBlock>lambdaQuery()
                .eq(UserBlock::getBlockerId, blockerId).eq(UserBlock::getBlockedId, blockedId));
    }

    default boolean exists(Long blockerId, Long blockedId) {
        return exists(Wrappers.<UserBlock>lambdaQuery()
                .eq(UserBlock::getBlockerId, blockerId).eq(UserBlock::getBlockedId, blockedId));
    }

    default boolean existsEitherDirection(Long firstUserId, Long secondUserId) {
        return exists(Wrappers.<UserBlock>lambdaQuery()
                .and(q -> q.eq(UserBlock::getBlockerId, firstUserId).eq(UserBlock::getBlockedId, secondUserId))
                .or(q -> q.eq(UserBlock::getBlockerId, secondUserId).eq(UserBlock::getBlockedId, firstUserId)));
    }

    @Select("""
            SELECT b.id, b.blocker_id, b.blocked_id, p.nickname AS blocked_nickname,
                   p.avatar_file_id,
                   b.created_at
            FROM user_blocks b
            LEFT JOIN user_profiles p ON p.user_id = b.blocked_id
            WHERE b.blocker_id = #{blockerId}
            ORDER BY b.created_at DESC, b.id DESC
            """)
    List<UserBlockView.Row> selectBlockedUsers(Long blockerId);

}
