package com.campusbridge.core.discovery.dto.view;

import io.swagger.v3.oas.annotations.media.Schema;
import com.campusbridge.core.common.enums.ContentItemType;
import com.campusbridge.core.task.enums.RewardType;

import java.time.LocalDateTime;

@Schema(description = "公开帖子或招募任务的摘要")
public record ContentItemView(
        ContentItemType itemType,
        Long sourceId,
        String title,
        String summary,
        Long authorId,
        String authorName,
        String category,
        String status,
        LocalDateTime createdAt,
        LocalDateTime sortTime,
        RewardType rewardType,
        Integer rewardAmount,
        String rewardDescription) {
}
