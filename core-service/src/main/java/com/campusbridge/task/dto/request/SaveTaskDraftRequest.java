package com.campusbridge.task.dto.request;

import com.campusbridge.common.enums.Campus;
import com.campusbridge.task.enums.MatchingMode;
import com.campusbridge.task.enums.RewardType;
import com.campusbridge.task.enums.TaskCategory;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.time.LocalDateTime;
import org.jspecify.annotations.Nullable;

@Schema(description = "可分次填写的任务草稿")
public record SaveTaskDraftRequest(
        @Schema(enumAsRef = true) @Nullable TaskCategory category,
        @Schema(description = "省略时沿用品类默认模式", enumAsRef = true) @Nullable MatchingMode matchingMode,
        @Size(max = 100) @Nullable String title,
        @Size(max = 2000) @Nullable String description,
        @Schema(enumAsRef = true) @Nullable Campus campus,
        @Size(max = 120) @Nullable String location,
        @Size(max = 120) @Nullable String deliveryLocation,
        @Nullable LocalDateTime deadline,
        @Nullable LocalDateTime deliveryDeadline,
        @Schema(enumAsRef = true) @Nullable RewardType rewardType,
        @Schema(description = "线下报酬正式提交时须填写说明，其他类型可留空")
        @Size(max = 200) @Nullable String rewardDescription,
        @Size(max = 500) @Nullable String completionStandard,
        @Nullable Boolean requiresProof,
        @Schema(description = "私密交付提示，可填写联系方式")
        @Size(max = 300) @Nullable String routeHint,
        @Schema(minimum = "1", description = "线上支付任务正式提交时须填正整数金额（元）")
        @Positive @Nullable Integer rewardAmount) {
}
