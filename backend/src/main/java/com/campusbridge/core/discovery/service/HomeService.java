package com.campusbridge.core.discovery.service;

import com.campusbridge.core.discovery.dto.view.HomePostView;
import com.campusbridge.core.discovery.dto.view.HomeRecommendationsView;
import com.campusbridge.core.discovery.dto.view.HomeTaskView;
import com.campusbridge.core.community.dto.view.PostView;
import com.campusbridge.core.task.dto.view.TaskView;
import com.campusbridge.core.task.enums.TaskStatus;
import com.campusbridge.core.community.mapper.PostMapper;
import com.campusbridge.core.task.mapper.TaskMapper;
import com.campusbridge.core.task.service.TaskReputations;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class HomeService {
    private final PostMapper postMapper;
    private final TaskMapper taskMapper;
    private final RecommendationService recommendationService;
    private final TaskReputations reputations;

    public HomeRecommendationsView getRecommendations(Long userId) {
        List<PostView> posts;
        List<TaskView> tasks;

        if (userId != null) {
            var preferences = recommendationService.getUserPreferences(userId);
            posts = recommendationService.getRecommendedPosts(preferences, 8);
            tasks = recommendationService.getRecommendedTasks(preferences, 6);
        } else {
            posts = postMapper.selectHotPosts(8);
            tasks = taskMapper.selectRecommendedTasks(TaskStatus.OPEN, 6);
        }

        reputations.attach(tasks);
        return new HomeRecommendationsView(
                posts.stream().map(this::toPublicPost).toList(),
                tasks.stream().map(this::toPublicTask).toList());
    }

    private HomePostView toPublicPost(PostView post) {
        return new HomePostView(post.getId(), post.getAuthorId(), post.getAuthorName(),
                post.getCategory(), post.getTitle(), post.getContent(),
                post.getReplyCount(), post.getLikeCount(), post.getCreatedAt());
    }

    private HomeTaskView toPublicTask(TaskView task) {
        return new HomeTaskView(task.getId(), task.getRequesterId(), task.getCategory(),
                task.getTitle(), task.getDescription(), task.getCampus(), task.getLocation(),
                task.getDeliveryLocation(), task.getDeadline(), task.getRewardType(), task.getRewardDescription(),
                task.getRewardAmount(), task.getMatchingMode(), task.getRequesterReputation());
    }
}
