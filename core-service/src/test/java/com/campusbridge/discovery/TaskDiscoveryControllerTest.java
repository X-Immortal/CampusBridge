package com.campusbridge.discovery;

import com.campusbridge.common.enums.Campus;
import com.campusbridge.discovery.controller.TaskDiscoveryController;
import com.campusbridge.discovery.service.TaskDiscoveryService;
import com.campusbridge.support.TestCaller;
import com.campusbridge.task.dto.query.TaskQuery;
import com.campusbridge.task.enums.RewardType;
import com.campusbridge.task.enums.TaskCategory;
import com.campusbridge.task.enums.TaskSort;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.web.method.annotation.AuthenticationPrincipalArgumentResolver;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static com.campusbridge.support.TestIds.uid;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class TaskDiscoveryControllerTest implements TestCaller {
    private MockMvc mvc;
    private TaskDiscoveryService tasks;

    @BeforeEach
    void setUp() {
        tasks = mock(TaskDiscoveryService.class);
        mvc = MockMvcBuilders.standaloneSetup(new TaskDiscoveryController(tasks))
                .setCustomArgumentResolvers(new AuthenticationPrincipalArgumentResolver()).build();
    }

    @Test
    void authenticatedListPassesTheCurrentUserToDiscovery() throws Exception {
        asVerified(uid(7));
        mvc.perform(get("/tasks")).andExpect(status().isOk());
        verify(tasks).listTasks(any(TaskQuery.class), eq(uid(7)));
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
        verify(tasks).listTasks(query.capture(), isNull());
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
}
