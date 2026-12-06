package com.campusbridge.core.discovery.dto.view;

import com.campusbridge.core.review.dto.view.PublicReputation;
import com.campusbridge.core.task.dto.view.TaskApplicationView;
import com.campusbridge.core.task.enums.MatchingMode;
import com.campusbridge.core.task.enums.RewardType;
import com.campusbridge.core.task.enums.TaskCategory;
import com.campusbridge.core.task.enums.TaskStatus;
import java.time.LocalDateTime;

public record MyTaskApplicationView(TaskApplicationView application, AppliedTaskView task) {
    public record AppliedTaskView(
            Long id,
            Long requesterId,
            Long providerId,
            Long currentFulfillmentId,
            Long sourceTaskId,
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
            TaskStatus status,
            LocalDateTime createdAt,
            LocalDateTime updatedAt,
            PublicReputation requesterReputation,
            PublicReputation providerReputation) {

        public static AppliedTaskView from(TaskListItemView item) {
            var task = item.task();
            return new AppliedTaskView(task.id(), task.requesterId(), task.providerId(), task.currentFulfillmentId(),
                    task.sourceTaskId(), task.requesterName(), task.providerName(), task.category(),
                    task.matchingMode(),
                    task.title(), task.description(), task.campus(), task.location(), task.deliveryLocation(),
                    task.deadline(), task.rewardType(), task.rewardDescription(), task.rewardAmount(),
                    task.completionStandard(), task.requiresProof(), task.status(), task.createdAt(), task.updatedAt(),
                    item.requesterReputation(), item.providerReputation());
        }
    }
}
