package com.campusbridge.discovery.dto.view;

import com.campusbridge.common.enums.Campus;
import com.campusbridge.task.enums.MatchingMode;
import com.campusbridge.task.enums.RewardType;
import com.campusbridge.task.enums.TaskCategory;
import java.time.LocalDateTime;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

public record HomeTaskView(UUID id, UUID requesterId, TaskCategory category, String title, String description,
        Campus campus, String location, @Nullable String deliveryLocation, LocalDateTime deadline,
        LocalDateTime deliveryDeadline, RewardType rewardType, @Nullable String rewardDescription,
        @Nullable Integer rewardAmount, MatchingMode matchingMode, TaskReputation requesterReputation) {
}
