package com.campusbridge.discovery.service;

import com.campusbridge.discovery.dto.UserPreferences;
import com.campusbridge.community.dto.view.PostView;
import com.campusbridge.task.dto.view.TaskView;
import java.util.List;
import java.util.UUID;

public interface RecommendationService {
    UserPreferences getUserPreferences(UUID userId);

    List<TaskView> getRecommendedTasks(UserPreferences preferences, int limit);

    List<PostView> getRecommendedPosts(UserPreferences preferences, int limit);
}
