package com.campusbridge.core.task;

import com.campusbridge.core.account.entity.User;
import com.campusbridge.core.account.enums.UserRole;
import com.campusbridge.core.account.security.UserPrincipal;
import org.junit.jupiter.api.AfterEach;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.method.annotation.AuthenticationPrincipalArgumentResolver;

import com.campusbridge.core.task.enums.TaskSort;
import com.campusbridge.core.task.controller.TaskController;
import com.campusbridge.core.task.dto.query.TaskQuery;
import com.campusbridge.core.task.dto.view.TaskPageView;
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
        TaskView task = new TaskView();
        task.setId(1L);
        task.setLocation("Public campus gate");
        task.setProviderId(2L);
        task.setProviderName("Provider");
        task.setRouteHint("Internal route");
        when(tasks.listTasks(any(TaskQuery.class)))
                .thenReturn(new TaskPageView(List.of(task), 1, 1, 20));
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
                .andExpect(jsonPath("$.data.tasks[0].location").value("Public campus gate"))
                .andExpect(jsonPath("$.data.tasks[0].providerId").doesNotExist())
                .andExpect(jsonPath("$.data.tasks[0].providerName").doesNotExist())
                .andExpect(jsonPath("$.data.tasks[0].routeHint").doesNotExist())
                .andExpect(jsonPath("$.data.tasks[0].sensitiveReason").doesNotExist());
    }

    @Test
    void authenticatedListKeepsExistingTaskFields() throws Exception {
        authenticate(1L);
        mvc.perform(get("/api/v1/tasks"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.tasks[0].providerId").value(2L))
                .andExpect(jsonPath("$.data.tasks[0].providerName").value("Provider"))
                .andExpect(jsonPath("$.data.tasks[0].routeHint").value("Internal route"));
    }
    @Test
    void publicQueryBindsFiltersWithoutAcceptingPrivateVisibility() throws Exception {
        mvc.perform(get("/api/v1/tasks")
                        .param("keyword", "parcel")
                        .param("category", "ERRAND")
                        .param("campus", "Test Campus")
                        .param("status", "OPEN")
                        .param("rewardType", "POINTS")
                        .param("requiresProof", "true")
                        .param("excludeExpired", "true")
                        .param("sortBy", "DEADLINE_ASC")
                        .param("page", "2")
                        .param("size", "5")
                        .param("includePrivate", "true"))
                .andExpect(status().isOk());

        ArgumentCaptor<TaskQuery> query = ArgumentCaptor.forClass(TaskQuery.class);
        verify(tasks).listTasks(query.capture());
        assertThat(query.getValue()).isEqualTo(TaskQuery.builder()
                .keyword("parcel").category(TaskCategory.ERRAND).campus("Test Campus")
                .status(TaskStatus.OPEN).rewardType(RewardType.POINTS).requiresProof(true)
                .excludeExpired(true).sortBy(TaskSort.DEADLINE_ASC).page(2).size(5).build());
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
                "com.campusbridge.core.task.mapper.TaskMapper.selectWithFilters");
        for (TaskSort sort : TaskSort.values()) {
            var query = TaskQuery.builder().sortBy(sort).build();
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
        User user = new User();
        user.setId(userId);
        user.setRole(UserRole.USER);
        user.setEnabled(1);
        UserPrincipal principal = new UserPrincipal(user);
        SecurityContextHolder.getContext().setAuthentication(
                UsernamePasswordAuthenticationToken.authenticated(principal, null, principal.getAuthorities()));
    }

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

}
