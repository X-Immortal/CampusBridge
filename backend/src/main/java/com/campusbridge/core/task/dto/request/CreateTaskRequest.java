package com.campusbridge.core.task.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import com.campusbridge.core.task.enums.MatchingMode;
import com.campusbridge.core.task.enums.RewardType;
import com.campusbridge.core.task.enums.TaskCategory;

import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.time.LocalDateTime;

@Schema(description = "任务发布字段")
public record CreateTaskRequest(
        @NotNull TaskCategory category,
        MatchingMode matchingMode,
        @NotBlank @Size(max = 100) String title,
        @NotBlank @Size(max = 2000) String description,
        @NotBlank @Size(max = 50) String campus,
        @NotBlank @Size(max = 120) String location,
        @Size(max = 120) String deliveryLocation,
        @NotNull @Future LocalDateTime deadline,
        @NotNull RewardType rewardType,
        @Size(max = 200) String rewardDescription,
        @NotBlank @Size(max = 500) String completionStandard,
        @NotNull Boolean requiresProof,
        @Size(max = 300) String routeHint,
        @Positive Integer rewardAmount) {
}
