package com.campusbridge.core.discovery.dto;

import com.campusbridge.core.community.enums.PostCategory;
import com.campusbridge.core.task.enums.RewardType;
import com.campusbridge.core.task.enums.TaskCategory;

import java.util.List;

public record UserPreferences(List<TaskCategory> preferredTaskCategories, List<String> preferredCampuses,
        List<RewardType> preferredRewardTypes, List<PostCategory> interactionCategories) {
}
