package com.campusbridge.task.dto.view;

import com.campusbridge.common.enums.Campus;
import com.campusbridge.task.entity.TaskDraft;
import com.campusbridge.task.enums.MatchingMode;
import com.campusbridge.task.enums.RewardType;
import com.campusbridge.task.enums.TaskCategory;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDateTime;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

public record TaskDraftView(
        UUID id,
        UUID requesterId,
        @Schema(minimum = "1") int draftVersion,
        @Schema(enumAsRef = true) @Nullable TaskCategory category,
        @Schema(enumAsRef = true) @Nullable MatchingMode matchingMode,
        @Nullable String title,
        @Nullable String description,
        @Schema(enumAsRef = true) @Nullable Campus campus,
        @Nullable String location,
        @Nullable String deliveryLocation,
        @Nullable LocalDateTime deadline,
        @Nullable LocalDateTime deliveryDeadline,
        @Schema(enumAsRef = true) @Nullable RewardType rewardType,
        @Nullable String rewardDescription,
        @Schema(description = "线上支付报酬金额（元）") @Nullable Integer rewardAmount,
        @Nullable String completionStandard,
        Boolean requiresProof,
        @Nullable String routeHint,
        LocalDateTime createdAt,
        LocalDateTime updatedAt) {

    public static TaskDraftView from(TaskDraft draft) {
        return new TaskDraftView(draft.getId(), draft.getRequesterId(), draft.getDraftVersion(),
                draft.getCategory(), draft.getMatchingMode(),
                draft.getTitle(), draft.getDescription(), draft.getCampus(), draft.getLocation(),
                draft.getDeliveryLocation(), draft.getDeadline(), draft.getDeliveryDeadline(),
                draft.getRewardType(), draft.getRewardDescription(),
                draft.getRewardAmount(), draft.getCompletionStandard(), draft.getRequiresProof(), draft.getRouteHint(),
                draft.getCreatedAt(), draft.getUpdatedAt());
    }
}
