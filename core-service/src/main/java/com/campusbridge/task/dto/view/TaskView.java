package com.campusbridge.task.dto.view;

import com.campusbridge.common.enums.Campus;
import com.campusbridge.task.entity.Task;
import com.campusbridge.task.enums.CancellationReason;
import com.campusbridge.task.enums.MatchingMode;
import com.campusbridge.task.enums.RewardType;
import com.campusbridge.task.enums.TaskCategory;
import com.campusbridge.task.enums.TaskStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDateTime;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

@Schema(description = "任务约定与进度")
public record TaskView(
        UUID id,
        UUID requesterId,
        @Nullable UUID providerId,
        Integer termsVersion,
        @Nullable String requesterName,
        @Nullable String providerName,
        TaskCategory category,
        MatchingMode matchingMode,
        String title,
        String description,
        Campus campus,
        String location,
        @Nullable String deliveryLocation,
        LocalDateTime deadline,
        LocalDateTime deliveryDeadline,
        RewardType rewardType,
        @Nullable String rewardDescription,
        @Schema(description = "线上支付报酬金额（元）") @Nullable Integer rewardAmount,
        String completionStandard,
        Boolean requiresProof,
        @Nullable String routeHint,
        TaskStatus status,
        LocalDateTime createdAt,
        LocalDateTime updatedAt,
        @Nullable String rejectionReason,
        @Nullable Integer candidateCount,
        @Nullable LocalDateTime acceptedAt,
        @Nullable LocalDateTime completedAt,
        @Nullable LocalDateTime cancelledAt,
        @Schema(enumAsRef = true) @Nullable CancellationReason cancellationReason) {

    public static @Nullable TaskView from(@Nullable Task entity) {
        if (entity == null) {
            return null;
        }
        return new TaskView(entity.getId(), entity.getRequesterId(), entity.getProviderId(),
                entity.getTermsVersion(),
                null, null, entity.getCategory(), entity.getMatchingMode(),
                entity.getTitle(), entity.getDescription(), entity.getCampus(), entity.getLocation(),
                entity.getDeliveryLocation(), entity.getDeadline(), entity.getDeliveryDeadline(),
                entity.getRewardType(),
                entity.getRewardDescription(),
                entity.getRewardAmount(), entity.getCompletionStandard(),
                Integer.valueOf(1).equals(entity.getRequiresProof()), entity.getRouteHint(), entity.getStatus(),
                entity.getCreatedAt(), entity.getUpdatedAt(), entity.getRejectionReason(), null,
                entity.getAcceptedAt(), entity.getCompletedAt(), entity.getCancelledAt(),
                entity.getCancellationReason());
    }
}
