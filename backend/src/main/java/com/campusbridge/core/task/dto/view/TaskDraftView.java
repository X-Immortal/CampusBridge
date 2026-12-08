package com.campusbridge.core.task.dto.view;

import io.swagger.v3.oas.annotations.media.Schema;
import com.campusbridge.core.task.entity.TaskDraft;
import com.campusbridge.core.task.enums.RewardType;
import com.campusbridge.core.task.enums.MatchingMode;
import com.campusbridge.core.task.enums.TaskCategory;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDateTime;

public record TaskDraftView(
        Long id,
        Long requesterId,
        TaskCategory category,
        MatchingMode matchingMode,
        String title,
        String description,
        String campus,
        String location,
        String deliveryLocation,
        LocalDateTime deadline,
        RewardType rewardType,
        String rewardDescription,
        @Schema(description = "线上支付报酬金额（元）") Integer rewardAmount,
        String completionStandard,
        Boolean requiresProof,
        String routeHint,
        LocalDateTime createdAt,
        LocalDateTime updatedAt) {

    public static TaskDraftView from(TaskDraft draft) {
        return new TaskDraftView(draft.getId(), draft.getRequesterId(), draft.getCategory(), draft.getMatchingMode(),
                draft.getTitle(), draft.getDescription(), draft.getCampus(), draft.getLocation(),
                draft.getDeliveryLocation(), draft.getDeadline(), draft.getRewardType(), draft.getRewardDescription(),
                draft.getRewardAmount(), draft.getCompletionStandard(), draft.getRequiresProof(), draft.getRouteHint(),
                draft.getCreatedAt(), draft.getUpdatedAt());
    }
}
