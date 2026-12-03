package com.campusbridge.core.dto.view;

import com.campusbridge.core.enums.RewardType;
import com.campusbridge.core.enums.TaskCategory;

import java.time.LocalDateTime;

public record HomeTaskView(Long id, Long requesterId, TaskCategory category, String title, String description,
        String campus, String location, String deliveryLocation, LocalDateTime deadline,
        RewardType rewardType, String rewardDescription) {
}
