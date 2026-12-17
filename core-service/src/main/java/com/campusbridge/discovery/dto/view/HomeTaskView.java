package com.campusbridge.discovery.dto.view;

import com.campusbridge.common.enums.Campus;
import com.campusbridge.task.enums.MatchingMode;
import com.campusbridge.task.enums.RewardType;
import com.campusbridge.task.enums.TaskCategory;
import java.time.LocalDateTime;

public record HomeTaskView(Long id, Long requesterId, TaskCategory category, String title, String description,
        Campus campus, String location, String deliveryLocation, LocalDateTime deadline, LocalDateTime deliveryDeadline,
        RewardType rewardType, String rewardDescription, Integer rewardAmount, MatchingMode matchingMode,
        TaskReputation requesterReputation) {
}
