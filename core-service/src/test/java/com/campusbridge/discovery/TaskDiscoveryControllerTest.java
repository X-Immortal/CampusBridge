package com.campusbridge.discovery;

import com.campusbridge.account.enums.UserRole;
import com.campusbridge.account.security.UserPrincipal;
import com.campusbridge.common.enums.Campus;
import com.campusbridge.common.page.PagedResult;
import com.campusbridge.discovery.controller.TaskDiscoveryController;
import com.campusbridge.discovery.dto.view.TaskListItemView;
import com.campusbridge.discovery.service.TaskDiscoveryService;
import com.campusbridge.task.dto.query.TaskQuery;
import com.campusbridge.task.dto.view.TaskView;
import com.campusbridge.task.enums.RewardType;
import com.campusbridge.task.enums.TaskCategory;
import com.campusbridge.task.enums.TaskSort;
import com.campusbridge.task.enums.TaskStatus;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.method.annotation.AuthenticationPrincipalArgumentResolver;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class TaskDiscoveryControllerTest {
    private MockMvc mvc;
    private TaskDiscoveryService tasks;

    @BeforeEach
    void setUp() {
        SecurityContextHolder.clearContext();
        tasks = mock(TaskDiscoveryService.class);
        var entity = new com.campusbridge.task.entity.Task();
        entity.setId(1L);
        entity.setRequesterId(10L);
        entity.setLocation("Public campus gate");
        entity.setStatus(TaskStatus.OPEN);
        var task = TaskView.from(entity);
        var publicItem = new TaskListItemView(task, null, null);
        when(tasks.listTasks(any(TaskQuery.class), org.mockito.ArgumentMatchers.isNull()))
                .thenReturn(new PagedResult<>(List.of(publicItem), 1, 20, 1L));
        when(tasks.listTasks(any(TaskQuery.class), org.mockito.ArgumentMatchers.anyLong()))
                .thenReturn(new PagedResult<>(List.of(new TaskListItemView(task, null, null)), 1, 20, 1L));
        mvc = MockMvcBuilders.standaloneSetup(new TaskDiscoveryController(tasks))
                .setCustomArgumentResolvers(new AuthenticationPrincipalArgumentResolver()).build();
    }

    @Test
    void anonymousListMasksTheSameFieldsAsTaskDetail() throws Exception {
        mvc.perform(get("/tasks"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(1))
                .andExpect(jsonPath("$.data.page").value(1))
                .andExpect(jsonPath("$.data.size").value(20))
                .andExpect(jsonPath("$.data.items[0].location").value("Public campus gate"))
                .andExpect(jsonPath("$.data.items[0].providerId").doesNotExist())
                .andExpect(jsonPath("$.data.items[0].providerName").doesNotExist())
                .andExpect(jsonPath("$.data.items[0].routeHint").doesNotExist())
                .andExpect(jsonPath("$.data.items[0].sensitiveReason").doesNotExist());
    }

    @Test
    void authenticatedListKeepsExistingTaskFields() throws Exception {
        authenticate(1L);
        mvc.perform(get("/tasks"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items[0].providerId").doesNotExist())
                .andExpect(jsonPath("$.data.items[0].providerName").doesNotExist())
                .andExpect(jsonPath("$.data.items[0].routeHint").doesNotExist());
    }
    @Test
    void publicQueryBindsFiltersWithoutAcceptingPrivateVisibility() throws Exception {
        mvc.perform(get("/tasks")
                        .param("keyword", "parcel")
                        .param("category", "ERRAND")
                        .param("campus", "仙林")
                        .param("rewardType", "ONLINE")
                        .param("sortBy", "DEADLINE_ASC")
                        .param("page", "2")
                        .param("size", "5")
                        .param("includePrivate", "true"))
                .andExpect(status().isOk());

        ArgumentCaptor<TaskQuery> query = ArgumentCaptor.forClass(TaskQuery.class);
        verify(tasks).listTasks(query.capture(), org.mockito.ArgumentMatchers.isNull());
        assertThat(query.getValue()).extracting(TaskQuery::getKeyword, TaskQuery::getCategory, TaskQuery::getCampus,
                TaskQuery::getRewardType, TaskQuery::getSortBy, TaskQuery::getPage, TaskQuery::getSize)
                .containsExactly("parcel", TaskCategory.ERRAND, Campus.仙林, RewardType.ONLINE,
                        TaskSort.DEADLINE_ASC, 2, 5);
    }

    @Test
    void invalidTaskFiltersAreRejected() throws Exception {
        mvc.perform(get("/tasks").param("campus", "校".repeat(51))).andExpect(status().isBadRequest());
        mvc.perform(get("/users/me/tasks").param("campus", "校".repeat(51))).andExpect(status().isBadRequest());
        mvc.perform(get("/tasks").param("sortBy", "UNKNOWN"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void mapperUsesEachTypedSort() {
        var configuration = new org.apache.ibatis.session.Configuration();
        configuration.addMapper(com.campusbridge.task.mapper.TaskMapper.class);
        var statement = configuration.getMappedStatement(
                "com.campusbridge.task.mapper.TaskMapper.selectRecruiting");
        for (TaskSort sort : TaskSort.values()) {
            var query = new TaskQuery();
            query.setSortBy(sort);
            String sql = statement.getBoundSql(java.util.Map.of("query", query)).getSql().replaceAll("\\s+", " ");
            String expected = switch (sort) {
                case OLDEST -> "ORDER BY t.created_at, t.id";
                case NEWEST, CREATED_AT_DESC -> "ORDER BY t.created_at DESC";
                case DEADLINE_ASC -> "ORDER BY t.deadline ASC";
                case DEADLINE_DESC -> "ORDER BY t.deadline DESC";
            };
            assertThat(sql).contains(expected);
        }
    }

    private void authenticate(Long userId) {
        UserPrincipal principal = new UserPrincipal(userId, null, UserRole.USER, true);
        SecurityContextHolder.getContext().setAuthentication(
                UsernamePasswordAuthenticationToken.authenticated(principal, null, principal.getAuthorities()));
    }

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

}
