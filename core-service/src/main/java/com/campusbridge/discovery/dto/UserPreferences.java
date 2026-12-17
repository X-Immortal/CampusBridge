package com.campusbridge.discovery.dto;

import com.campusbridge.common.enums.Campus;
import com.campusbridge.task.enums.RewardType;
import com.campusbridge.task.enums.TaskCategory;

import java.util.List;

public record UserPreferences(List<TaskCategory> preferredTaskCategories, List<Campus> preferredCampuses,
        List<RewardType> preferredRewardTypes, List<String> interactionTags) {
}
