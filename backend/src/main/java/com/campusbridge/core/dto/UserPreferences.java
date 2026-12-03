package com.campusbridge.core.dto;

import com.campusbridge.core.enums.PostCategory;
import com.campusbridge.core.enums.RewardType;
import com.campusbridge.core.enums.TaskCategory;

import java.util.List;

public record UserPreferences(List<TaskCategory> preferredTaskCategories, List<String> preferredCampuses,
        List<RewardType> preferredRewardTypes, List<PostCategory> interactionCategories) {
}
