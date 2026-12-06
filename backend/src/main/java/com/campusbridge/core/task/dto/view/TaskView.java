package com.campusbridge.core.task.dto.view;

import io.swagger.v3.oas.annotations.media.Schema;
import com.campusbridge.core.task.entity.Task;
import com.campusbridge.core.task.enums.RewardType;
import com.campusbridge.core.task.enums.MatchingMode;
import com.campusbridge.core.task.enums.TaskCategory;
import com.campusbridge.core.task.enums.TaskStatus;
import com.campusbridge.core.review.dto.view.PublicReputation;

import java.time.LocalDateTime;

@Schema(description = "任务摘要及当前履约信息")
public record TaskView(
        Long id,
        Long requesterId,
        Long providerId,
        Long currentFulfillmentId,
        Long sourceTaskId,
        PublicReputation requesterReputation,
        PublicReputation providerReputation,
        String requesterName,
        String providerName,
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
        Integer rewardAmount,
        String completionStandard,
        Boolean requiresProof,
        String routeHint,
        TaskStatus status,
        LocalDateTime createdAt,
        LocalDateTime updatedAt) {

    public static TaskView from(Task entity) {
        if (entity == null) {
            return null;
        }
        return new TaskView(entity.getId(), entity.getRequesterId(), null, entity.getCurrentFulfillmentId(),
                entity.getSourceTaskId(), null, null, null, null, entity.getCategory(), entity.getMatchingMode(),
                entity.getTitle(), entity.getDescription(), entity.getCampus(), entity.getLocation(),
                entity.getDeliveryLocation(), entity.getDeadline(), entity.getRewardType(),
                entity.getRewardDescription(),
                entity.getRewardAmount(), entity.getCompletionStandard(),
                Integer.valueOf(1).equals(entity.getRequiresProof()), entity.getRouteHint(), entity.getStatus(),
                entity.getCreatedAt(), entity.getUpdatedAt());
    }

    public TaskView withReputations(PublicReputation requester, PublicReputation provider) {
        return new TaskView(id, requesterId, providerId, currentFulfillmentId, sourceTaskId, requester, provider,
                requesterName, providerName, category, matchingMode, title, description, campus, location,
                deliveryLocation, deadline, rewardType, rewardDescription, rewardAmount, completionStandard,
                requiresProof, routeHint,
                status, createdAt, updatedAt);
    }

    public TaskView withoutPrivateDeliveryDetails() {
        return new TaskView(id, requesterId, null, currentFulfillmentId, sourceTaskId, requesterReputation, null,
                requesterName, null, category, matchingMode, title, description, campus, location, deliveryLocation,
                deadline, rewardType, rewardDescription, rewardAmount, completionStandard, requiresProof, null,
                status, createdAt, updatedAt);
    }
}
