package com.campusbridge.core.discovery.dto.view;

import com.campusbridge.core.task.enums.RewardType;
import com.campusbridge.core.task.enums.TaskCategory;

import com.campusbridge.core.review.dto.view.PublicReputation;
import com.campusbridge.core.task.enums.MatchingMode;
import java.time.LocalDateTime;

public record HomeTaskView(Long id, Long requesterId, TaskCategory category, String title, String description,
        String campus, String location, String deliveryLocation, LocalDateTime deadline,
        RewardType rewardType, String rewardDescription, Integer rewardAmount, MatchingMode matchingMode,
        PublicReputation requesterReputation) {
}
