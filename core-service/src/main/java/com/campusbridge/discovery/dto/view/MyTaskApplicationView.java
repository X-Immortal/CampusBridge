package com.campusbridge.discovery.dto.view;

import com.campusbridge.common.enums.Campus;
import com.campusbridge.task.dto.view.TaskApplicationView;
import com.campusbridge.task.enums.MatchingMode;
import com.campusbridge.task.enums.RewardType;
import com.campusbridge.task.enums.TaskCategory;
import com.campusbridge.task.enums.TaskStatus;
import java.time.LocalDateTime;

public record MyTaskApplicationView(TaskApplicationView application, AppliedTaskView task) {
    public record AppliedTaskView(
            Long id,
            Long requesterId,
            Long providerId,
            Integer termsVersion,
            String requesterName,
            String providerName,
            TaskCategory category,
            MatchingMode matchingMode,
            String title,
            String description,
            Campus campus,
            String location,
            String deliveryLocation,
            LocalDateTime deadline,
            LocalDateTime deliveryDeadline,
            RewardType rewardType,
            String rewardDescription,
            Integer rewardAmount,
            String completionStandard,
            Boolean requiresProof,
            TaskStatus status,
            LocalDateTime createdAt,
            LocalDateTime updatedAt,
            TaskReputation requesterReputation,
            TaskReputation providerReputation) {

        public static AppliedTaskView from(TaskListItemView item) {
            var task = item.task();
            return new AppliedTaskView(task.id(), task.requesterId(), task.providerId(), task.termsVersion(),
                    task.requesterName(), task.providerName(), task.category(),
                    task.matchingMode(),
                    task.title(), task.description(), task.campus(), task.location(), task.deliveryLocation(),
                    task.deadline(), task.deliveryDeadline(), task.rewardType(),
                    task.rewardDescription(), task.rewardAmount(),
                    task.completionStandard(), task.requiresProof(), task.status(), task.createdAt(), task.updatedAt(),
                    item.requesterReputation(), item.providerReputation());
        }
    }
}
