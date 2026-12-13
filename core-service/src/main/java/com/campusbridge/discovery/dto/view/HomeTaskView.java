package com.campusbridge.discovery.dto.view;

import com.campusbridge.task.enums.RewardType;
import com.campusbridge.task.enums.TaskCategory;

import com.campusbridge.review.dto.view.PublicReputation;
import com.campusbridge.task.enums.MatchingMode;
import java.time.LocalDateTime;

public record HomeTaskView(Long id, Long requesterId, TaskCategory category, String title, String description,
        String campus, String location, String deliveryLocation, LocalDateTime deadline, LocalDateTime deliveryDeadline,
        RewardType rewardType, String rewardDescription, Integer rewardAmount, MatchingMode matchingMode,
        PublicReputation requesterReputation) {
}
