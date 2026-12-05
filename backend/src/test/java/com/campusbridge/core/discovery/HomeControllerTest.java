package com.campusbridge.core.discovery;

import com.campusbridge.core.discovery.service.HomeService;

import com.campusbridge.core.common.ApiResponse;
import com.campusbridge.core.discovery.controller.HomeController;
import com.campusbridge.core.discovery.dto.view.HomeRecommendationsView;
import com.campusbridge.core.community.dto.view.PostView;
import com.campusbridge.core.task.dto.view.TaskView;
import com.campusbridge.core.task.enums.TaskStatus;
import com.campusbridge.core.task.entity.Task;
import com.campusbridge.core.community.mapper.PostMapper;
import com.campusbridge.core.task.mapper.TaskMapper;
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
    private PostMapper postMapper;

    @Mock
    private TaskMapper taskMapper;

    @Mock
    private com.campusbridge.core.task.service.TaskReputations reputations;

    @Mock
    private RecommendationService recommendationService;

    @Test
    void recommendationsExposeOnlyPublicTaskAndPostFields() {
        var post = new PostView(1L, 2L, "同学甲", null, "热门帖子", null, null,
                null, null, null, null, null, null);
        var task = new Task();
        task.setId(3L);
        task.setRequesterId(4L);
        task.setTitle("代取快递");
        task.setDeliveryLocation("5号宿舍楼");
        task.setRouteHint("不应公开的内部路线信息");

        when(postMapper.selectHotPosts(8)).thenReturn(List.of(post));
        var candidates = List.of(TaskView.from(task));
        when(taskMapper.selectRecommendedTasks(TaskStatus.OPEN, 6)).thenReturn(candidates);
        when(reputations.attach(candidates)).thenReturn(candidates);

        ApiResponse<HomeRecommendationsView> result = new HomeController(new HomeService(postMapper, taskMapper,
                recommendationService, reputations)).getRecommendations(null);
        HomeRecommendationsView data = result.getData();
        var json = new com.fasterxml.jackson.databind.ObjectMapper().findAndRegisterModules().valueToTree(data);
        assertThat(json.at("/hotPosts/0/authorName").asText()).isEqualTo("同学甲");
        assertThat(json.at("/latestTasks/0/deliveryLocation").asText()).isEqualTo("5号宿舍楼");
        assertThat(json.at("/latestTasks/0").has("sensitiveReason")).isFalse();
        assertThat(json.at("/latestTasks/0").has("routeHint")).isFalse();
        assertThat(json.at("/latestTasks/0").has("providerId")).isFalse();
    }
}
