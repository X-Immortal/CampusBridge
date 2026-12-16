package com.campusbridge.task.dto.view;

import com.campusbridge.task.enums.RewardType;
import com.campusbridge.task.enums.TaskNextAction;
import com.campusbridge.task.enums.TaskRole;
import com.campusbridge.task.enums.TaskStatus;
import java.time.LocalDateTime;

public record TaskOverviewItem(
        long taskId, String title, TaskRole myRole, TaskStatus taskStatus, Long peerId, String peerName,
        TaskNextAction nextAction, int candidateCount, LocalDateTime deadline,
        LocalDateTime submittedAt, LocalDateTime dueAt, LocalDateTime updatedAt,
        RewardType rewardType, Integer rewardAmount, String rewardDescription,
        LocalDateTime deliveryDeadline, LocalDateTime cancellationAt, Long negotiationId, Long proofId) {
}
