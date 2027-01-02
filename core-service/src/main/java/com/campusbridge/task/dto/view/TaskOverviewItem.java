package com.campusbridge.task.dto.view;

import com.campusbridge.task.enums.RewardType;
import com.campusbridge.task.enums.TaskNextAction;
import com.campusbridge.task.enums.TaskRole;
import com.campusbridge.task.enums.TaskStatus;
import java.time.LocalDateTime;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

public record TaskOverviewItem(
        UUID taskId, String title, TaskRole myRole, TaskStatus taskStatus, @Nullable UUID peerId,
        @Nullable String peerName, TaskNextAction nextAction, int candidateCount, LocalDateTime deadline,
        @Nullable LocalDateTime submittedAt, LocalDateTime dueAt, LocalDateTime updatedAt, RewardType rewardType,
        @Nullable Integer rewardAmount, @Nullable String rewardDescription, LocalDateTime deliveryDeadline,
        @Nullable LocalDateTime cancellationAt, @Nullable UUID negotiationId, @Nullable UUID proofId) {
}
