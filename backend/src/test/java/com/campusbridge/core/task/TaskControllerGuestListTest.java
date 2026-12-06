package com.campusbridge.core.task;

import com.campusbridge.core.account.enums.UserRole;
import com.campusbridge.core.account.security.UserPrincipal;
import org.junit.jupiter.api.AfterEach;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.method.annotation.AuthenticationPrincipalArgumentResolver;

import com.campusbridge.core.task.enums.TaskSort;
import com.campusbridge.core.task.controller.TaskController;
import com.campusbridge.core.task.dto.query.TaskQuery;
import com.campusbridge.core.common.PagedResult;
import com.campusbridge.core.task.dto.view.TaskView;
import com.campusbridge.core.task.enums.RewardType;
import com.campusbridge.core.task.enums.TaskCategory;
import com.campusbridge.core.task.enums.TaskStatus;
import com.campusbridge.core.task.service.CompletionService;
import com.campusbridge.core.task.service.TaskDetailService;
import com.campusbridge.core.task.service.TaskService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class TaskControllerGuestListTest {
    private MockMvc mvc;
    private TaskService tasks;

    @BeforeEach
    void setUp() {
        SecurityContextHolder.clearContext();
        tasks = mock(TaskService.class);
        var task = new TaskView(1L, 10L, 2L, null, null, null, null, null, "Provider", null, null,
                null, null, null, "Public campus gate", null, null, null, null, null, null, null,
                "Internal route", TaskStatus.OPEN, null, null);
        when(tasks.listTasks(any(TaskQuery.class), org.mockito.ArgumentMatchers.isNull()))
                .thenReturn(new PagedResult<>(List.of(task.withoutPrivateDeliveryDetails()), 1, 20, 1L));
        when(tasks.listTasks(any(TaskQuery.class), org.mockito.ArgumentMatchers.anyLong()))
                .thenReturn(new PagedResult<>(List.of(task), 1, 20, 1L));
        mvc = MockMvcBuilders.standaloneSetup(new TaskController(
                tasks, mock(TaskDetailService.class), mock(CompletionService.class),
                mock(com.campusbridge.core.task.service.TaskApplicationService.class)))
                .setCustomArgumentResolvers(new AuthenticationPrincipalArgumentResolver()).build();
    }

    @Test
    void anonymousListMasksTheSameFieldsAsTaskDetail() throws Exception {
        mvc.perform(get("/api/v1/tasks"))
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
        mvc.perform(get("/api/v1/tasks"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items[0].providerId").value(2L))
                .andExpect(jsonPath("$.data.items[0].providerName").value("Provider"))
                .andExpect(jsonPath("$.data.items[0].routeHint").value("Internal route"));
    }
    @Test
    void publicQueryBindsFiltersWithoutAcceptingPrivateVisibility() throws Exception {
        mvc.perform(get("/api/v1/tasks")
                        .param("keyword", "parcel")
                        .param("category", "ERRAND")
                        .param("campus", "Test Campus")
                        .param("rewardType", "POINTS")
                        .param("requiresProof", "true")
                        .param("sortBy", "DEADLINE_ASC")
                        .param("page", "2")
                        .param("size", "5")
                        .param("includePrivate", "true"))
                .andExpect(status().isOk());

        ArgumentCaptor<TaskQuery> query = ArgumentCaptor.forClass(TaskQuery.class);
        verify(tasks).listTasks(query.capture(), org.mockito.ArgumentMatchers.isNull());
        assertThat(query.getValue()).extracting(TaskQuery::getKeyword, TaskQuery::getCategory, TaskQuery::getCampus,
                TaskQuery::getRewardType, TaskQuery::getRequiresProof, TaskQuery::getSortBy, TaskQuery::getPage,
                TaskQuery::getSize)
                .containsExactly("parcel", TaskCategory.ERRAND, "Test Campus", RewardType.POINTS, true,
                        TaskSort.DEADLINE_ASC, 2, 5);
    }

    @Test
    void invalidSortIsRejectedInsteadOfFallingBack() throws Exception {
        mvc.perform(get("/api/v1/tasks").param("sortBy", "UNKNOWN"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void mapperUsesEachTypedSort() {
        var configuration = new org.apache.ibatis.session.Configuration();
        configuration.addMapper(com.campusbridge.core.task.mapper.TaskMapper.class);
        var statement = configuration.getMappedStatement(
                "com.campusbridge.core.task.mapper.TaskMapper.selectRecruiting");
        for (TaskSort sort : TaskSort.values()) {
            var query = new TaskQuery();
            query.setSortBy(sort);
            String sql = statement.getBoundSql(java.util.Map.of("query", query)).getSql().replaceAll("\\s+", " ");
            String expected = switch (sort) {
                case CREATED_AT_DESC -> "ORDER BY t.created_at DESC";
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
