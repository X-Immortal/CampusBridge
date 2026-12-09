package com.campusbridge.core.discovery;

import com.campusbridge.core.discovery.service.impl.HomeServiceImpl;

import com.campusbridge.core.common.ApiResponse;
import com.campusbridge.core.discovery.controller.HomeController;
import com.campusbridge.core.discovery.dto.view.HomeRecommendationsView;
import com.campusbridge.core.discovery.dto.view.TaskListItemView;
import com.campusbridge.core.community.dto.view.PostView;
import com.campusbridge.core.task.dto.view.TaskView;
import com.campusbridge.core.task.entity.Task;
import com.campusbridge.core.community.service.PostService;
import com.campusbridge.core.task.service.TaskService;
import com.campusbridge.core.discovery.service.RecommendationService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class HomeControllerTest {
    @Mock
    private PostService postService;

    @Mock
    private TaskService taskService;

    @Mock
    private com.campusbridge.core.discovery.service.TaskReputations reputations;

    @Mock
    private RecommendationService recommendationService;

    @Test
    void recommendationsExposeOnlyPublicTaskAndPostFields() {
        var post = new PostView(1L, 2L, "同学甲", null, null, "热门帖子", null, null,
                null, null, null, null, null, null);
        var task = new Task();
        task.setId(3L);
        task.setRequesterId(4L);
        task.setTitle("代取快递");
        task.setDeliveryLocation("5号宿舍楼");
        task.setRouteHint("不应公开的内部路线信息");

        when(postService.hotPosts(8)).thenReturn(List.of(post));
        var candidates = List.of(TaskView.from(task));
        when(taskService.recruitingCandidates(6)).thenReturn(candidates);
        when(reputations.attach(candidates)).thenReturn(List.of(new TaskListItemView(candidates.get(0), null, null)));

        ApiResponse<HomeRecommendationsView> result = new HomeController(new HomeServiceImpl(postService, taskService,
                recommendationService, reputations)).getRecommendations(null);
        HomeRecommendationsView data = result.data();
        var json = new com.fasterxml.jackson.databind.ObjectMapper().findAndRegisterModules().valueToTree(data);
        assertThat(json.at("/hotPosts/0/authorName").asText()).isEqualTo("同学甲");
        assertThat(json.at("/latestTasks/0/deliveryLocation").asText()).isEqualTo("5号宿舍楼");
        assertThat(json.at("/latestTasks/0").has("sensitiveReason")).isFalse();
        assertThat(json.at("/latestTasks/0").has("routeHint")).isFalse();
        assertThat(json.at("/latestTasks/0").has("providerId")).isFalse();
    }
}
