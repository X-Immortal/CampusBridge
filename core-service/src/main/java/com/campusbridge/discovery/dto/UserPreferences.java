package com.campusbridge.discovery.dto;

import com.campusbridge.task.enums.RewardType;
import com.campusbridge.task.enums.TaskCategory;

import java.util.List;

public record UserPreferences(List<TaskCategory> preferredTaskCategories, List<String> preferredCampuses,
        List<RewardType> preferredRewardTypes, List<String> interactionTags) {
}
