package com.campusbridge.core.service;

import com.campusbridge.core.dto.UserPreferences;
import com.campusbridge.core.dto.view.PostView;
import com.campusbridge.core.dto.view.TaskView;

import java.util.List;

public interface RecommendationService {
    UserPreferences getUserPreferences(Long userId);

    List<TaskView> getRecommendedTasks(Long userId, int limit);

    List<PostView> getRecommendedPosts(Long userId, int limit);
}
