package com.campusbridge.task.dto.request;

import com.campusbridge.common.enums.Campus;
import com.campusbridge.task.enums.MatchingMode;
import com.campusbridge.task.enums.RewardType;
import com.campusbridge.task.enums.TaskCategory;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.time.LocalDateTime;
import org.jspecify.annotations.Nullable;

@Schema(description = "招募期编辑字段")
public record EditTaskRequest(
        @NotNull @Positive Integer termsVersion,
        @NotNull TaskCategory category,
        @Schema(description = "省略时沿用品类默认模式", enumAsRef = true) @Nullable MatchingMode matchingMode,
        @NotBlank @Size(min = 1, max = 100) String title,
        @NotBlank @Size(min = 1, max = 2000) String description,
        @NotNull Campus campus,
        @NotBlank @Size(min = 1, max = 120) String location,
        @Size(max = 120) @Nullable String deliveryLocation,
        @NotNull @Future LocalDateTime deadline,
        @NotNull LocalDateTime deliveryDeadline,
        @NotNull RewardType rewardType,
        @Schema(description = "线下报酬正式提交时须填写说明，其他类型可留空")
        @Size(max = 200) @Nullable String rewardDescription,
        @NotBlank @Size(min = 1, max = 500) String completionStandard,
        @NotNull Boolean requiresProof,
        @Schema(description = "私密交付提示，可填写联系方式")
        @Size(max = 300) @Nullable String routeHint,
        @Schema(minimum = "1", description = "线上支付任务正式提交时须填正整数金额（元）")
        @Positive @Nullable Integer rewardAmount) {
    public CreateTaskRequest terms() {
        return new CreateTaskRequest(category, matchingMode, title, description, campus, location, deliveryLocation,
                deadline, deliveryDeadline, rewardType, rewardDescription, completionStandard, requiresProof,
                routeHint, rewardAmount);
    }
}
