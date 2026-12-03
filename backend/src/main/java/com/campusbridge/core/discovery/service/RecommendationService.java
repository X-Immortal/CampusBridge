package com.campusbridge.core.discovery.service;

import com.campusbridge.core.discovery.dto.UserPreferences;
import com.campusbridge.core.community.dto.view.PostView;
import com.campusbridge.core.task.dto.view.TaskView;

import java.util.List;

public interface RecommendationService {
    UserPreferences getUserPreferences(Long userId);

    List<TaskView> getRecommendedTasks(Long userId, int limit);

    List<PostView> getRecommendedPosts(Long userId, int limit);
}
