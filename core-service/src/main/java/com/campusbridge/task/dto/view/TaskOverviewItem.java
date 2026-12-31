package com.campusbridge.task.dto.view;

import com.campusbridge.task.enums.RewardType;
import com.campusbridge.task.enums.TaskNextAction;
import com.campusbridge.task.enums.TaskRole;
import com.campusbridge.task.enums.TaskStatus;
import java.time.LocalDateTime;
import org.jspecify.annotations.Nullable;

public record TaskOverviewItem(
        long taskId, String title, TaskRole myRole, TaskStatus taskStatus, @Nullable Long peerId,
        @Nullable String peerName, TaskNextAction nextAction, int candidateCount, LocalDateTime deadline,
        @Nullable LocalDateTime submittedAt, LocalDateTime dueAt, LocalDateTime updatedAt, RewardType rewardType,
        @Nullable Integer rewardAmount, @Nullable String rewardDescription, LocalDateTime deliveryDeadline,
        @Nullable LocalDateTime cancellationAt, @Nullable Long negotiationId, @Nullable Long proofId) {
}
