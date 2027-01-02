package com.campusbridge.discovery.service.impl;

import com.campusbridge.discovery.service.HomeService;
import com.campusbridge.discovery.service.RecommendationService;
import com.campusbridge.discovery.dto.view.HomePostView;
import com.campusbridge.discovery.dto.view.HomeRecommendationsView;
import com.campusbridge.discovery.dto.view.HomeTaskView;
import com.campusbridge.community.dto.view.PostView;
import com.campusbridge.task.dto.view.TaskView;
import com.campusbridge.community.service.PostService;
import com.campusbridge.task.service.TaskService;
import com.campusbridge.discovery.service.TaskReputations;
import com.campusbridge.discovery.dto.view.TaskListItemView;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;

@Service
@RequiredArgsConstructor
public class HomeServiceImpl implements HomeService {
    private final PostService postService;
    private final TaskService taskService;
    private final RecommendationService recommendationService;
    private final TaskReputations reputations;

    @Override
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public HomeRecommendationsView getRecommendations(UUID userId) {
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
                post.tags(), post.title(), post.content(),
                post.replyCount(), post.likeCount(), post.createdAt());
    }

    private HomeTaskView toPublicTask(TaskListItemView item) {
        var task = item.task();
        return new HomeTaskView(task.id(), task.requesterId(), task.category(),
                task.title(), task.description(), task.campus(), task.location(),
                task.deliveryLocation(), task.deadline(), task.deliveryDeadline(), task.rewardType(),
                task.rewardDescription(),
                task.rewardAmount(), task.matchingMode(), item.requesterReputation());
    }
}
