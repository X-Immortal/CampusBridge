package com.campusbridge.community.mapper;

import com.campusbridge.community.enums.InteractionTargetType;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.campusbridge.community.entity.PostInteraction;
import com.campusbridge.community.enums.PostInteractionType;
import java.util.UUID;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import java.util.List;

@Mapper
public interface PostInteractionMapper extends BaseMapper<PostInteraction> {

    default PostInteraction selectByUserTargetType(
            UUID userId,
            InteractionTargetType targetType,
            UUID targetId,
            PostInteractionType type) {
        return selectOne(Wrappers.<PostInteraction>lambdaQuery()
                .eq(PostInteraction::getUserId, userId).eq(PostInteraction::getTargetType, targetType)
                .eq(PostInteraction::getTargetId, targetId).eq(PostInteraction::getType, type).last("LIMIT 1"));
    }

    default int deleteByUserTargetType(
            UUID userId,
            InteractionTargetType targetType,
            UUID targetId,
            PostInteractionType type) {
        return delete(Wrappers.<PostInteraction>lambdaQuery()
                .eq(PostInteraction::getUserId, userId).eq(PostInteraction::getTargetType, targetType)
                .eq(PostInteraction::getTargetId, targetId).eq(PostInteraction::getType, type));
    }

    List<String> selectPreferredPostTags(
            @Param("userId") UUID userId,
            @Param("limit") int limit);
}
