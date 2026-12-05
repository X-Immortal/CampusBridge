package com.campusbridge.core.task.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import com.campusbridge.core.task.enums.MatchingMode;
import com.campusbridge.core.task.enums.RewardType;
import com.campusbridge.core.task.enums.TaskCategory;

import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.time.LocalDateTime;

@Schema(description = "可分次填写的任务草稿")
public record SaveTaskDraftRequest(
        TaskCategory category,
        MatchingMode matchingMode,
        @Size(max = 100) String title,
        @Size(max = 2000) String description,
        @Size(max = 50) String campus,
        @Size(max = 120) String location,
        @Size(max = 120) String deliveryLocation,
        LocalDateTime deadline,
        RewardType rewardType,
        @Size(max = 200) String rewardDescription,
        @Size(max = 500) String completionStandard,
        Boolean requiresProof,
        @Size(max = 300) String routeHint,
        @Positive Integer rewardAmount) {
}
