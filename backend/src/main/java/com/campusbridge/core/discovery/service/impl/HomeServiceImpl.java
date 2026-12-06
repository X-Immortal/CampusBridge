package com.campusbridge.core.discovery.service.impl;

import com.campusbridge.core.discovery.service.HomeService;
import com.campusbridge.core.discovery.service.RecommendationService;

import com.campusbridge.core.discovery.dto.view.HomePostView;
import com.campusbridge.core.discovery.dto.view.HomeRecommendationsView;
import com.campusbridge.core.discovery.dto.view.HomeTaskView;
import com.campusbridge.core.community.dto.view.PostView;
import com.campusbridge.core.task.dto.view.TaskView;
import com.campusbridge.core.community.service.PostService;
import com.campusbridge.core.task.service.TaskService;
import com.campusbridge.core.discovery.service.TaskReputations;
import com.campusbridge.core.discovery.dto.view.TaskListItemView;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class HomeServiceImpl implements HomeService {
    private final PostService postService;
    private final TaskService taskService;
    private final RecommendationService recommendationService;
    private final TaskReputations reputations;

    @Override
    public HomeRecommendationsView getRecommendations(Long userId) {
        List<PostView> posts;
        List<TaskView> tasks;

        if (userId != null) {
            var preferences = recommendationService.getUserPreferences(userId);
            posts = recommendationService.getRecommendedPosts(preferences, 8);
            tasks = recommendationService.getRecommendedTasks(preferences, 6);
        } else {
            posts = postService.hotPosts(8);
            tasks = taskService.recruitingCandidates(6);
        }

        return new HomeRecommendationsView(
                posts.stream().map(this::toPublicPost).toList(),
                reputations.attach(tasks).stream().map(this::toPublicTask).toList());
    }

    private HomePostView toPublicPost(PostView post) {
        return new HomePostView(post.id(), post.authorId(), post.authorName(),
                post.category(), post.title(), post.content(),
                post.replyCount(), post.likeCount(), post.createdAt());
    }

    private HomeTaskView toPublicTask(TaskListItemView item) {
        var task = item.task();
        return new HomeTaskView(task.id(), task.requesterId(), task.category(),
                task.title(), task.description(), task.campus(), task.location(),
                task.deliveryLocation(), task.deadline(), task.rewardType(), task.rewardDescription(),
                task.rewardAmount(), task.matchingMode(), item.requesterReputation());
    }
}
