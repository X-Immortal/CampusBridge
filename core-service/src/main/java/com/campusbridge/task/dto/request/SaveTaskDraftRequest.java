package com.campusbridge.task.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import com.campusbridge.common.enums.Campus;
import com.campusbridge.task.enums.MatchingMode;
import com.campusbridge.task.enums.RewardType;
import com.campusbridge.task.enums.TaskCategory;

import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.time.LocalDateTime;

@Schema(description = "可分次填写的任务草稿")
public record SaveTaskDraftRequest(
        TaskCategory category,
        @Schema(description = "省略时沿用品类默认模式") MatchingMode matchingMode,
        @Size(max = 100) String title,
        @Size(max = 2000) String description,
        Campus campus,
        @Size(max = 120) String location,
        @Size(max = 120) String deliveryLocation,
        LocalDateTime deadline,
        LocalDateTime deliveryDeadline,
        RewardType rewardType,
        @Schema(types = {"string", "null"}, description = "线下报酬正式提交时须填写说明，其他类型可留空")
        @Size(max = 200) String rewardDescription,
        @Size(max = 500) String completionStandard,
        Boolean requiresProof,
        @Schema(description = "私密交付提示，可填写联系方式")
        @Size(max = 300) String routeHint,
        @Schema(types = {"integer", "null"}, minimum = "1", description = "线上支付任务正式提交时须填正整数金额（元）")
        @Positive Integer rewardAmount) {
}
