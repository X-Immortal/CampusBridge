package com.campusbridge.discovery;

import com.campusbridge.discovery.service.impl.HomeServiceImpl;
import com.campusbridge.common.web.ApiResponse;
import com.campusbridge.discovery.controller.HomeController;
import com.campusbridge.discovery.dto.view.HomeRecommendationsView;
import com.campusbridge.discovery.dto.view.TaskListItemView;
import com.campusbridge.community.dto.view.PostView;
import com.campusbridge.task.dto.view.TaskView;
import com.campusbridge.task.entity.Task;
import com.campusbridge.community.service.PostService;
import com.campusbridge.task.service.TaskService;
import com.campusbridge.discovery.service.RecommendationService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import java.util.List;

import static com.campusbridge.support.TestIds.uid;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class HomeControllerTest {
    @Mock
    private PostService postService;

    @Mock
    private TaskService taskService;

    @Mock
    private com.campusbridge.discovery.service.TaskReputations reputations;

    @Mock
    private RecommendationService recommendationService;

    @Test
    void recommendationsExposeOnlyPublicTaskAndPostFields() {
        var post = new PostView(uid(1), uid(2), "同学甲", null, null, "热门帖子", null, null,
                null, null, null, null, null, 0, null, null, null, null);
        var task = new Task();
        task.setId(uid(3));
        task.setRequesterId(uid(4));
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
