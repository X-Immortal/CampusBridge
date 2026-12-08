package com.campusbridge.core.discovery.dto.view;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import com.campusbridge.core.common.enums.ContentItemType;
import com.campusbridge.core.task.enums.RewardType;

import java.time.LocalDateTime;
import java.util.List;

@Schema(description = "公开帖子或招募任务的摘要")
public record ContentItemView(
        ContentItemType itemType,
        Long sourceId,
        String title,
        String summary,
        Long authorId,
        String authorName,
        @JsonInclude(JsonInclude.Include.NON_NULL)
        @Schema(description = "任务品类，仅任务条目返回") String category,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) List<String> tags,
        String status,
        LocalDateTime createdAt,
        LocalDateTime sortTime,
        RewardType rewardType,
        @Schema(description = "线上支付报酬金额（元）") Integer rewardAmount,
        String rewardDescription) {
    public ContentItemView {
        tags = tags == null ? List.of() : tags.stream().sorted().toList();
    }
}
