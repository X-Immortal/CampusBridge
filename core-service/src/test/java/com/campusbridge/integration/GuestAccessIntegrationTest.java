package com.campusbridge.integration;

import com.campusbridge.community.service.PostService;
import com.campusbridge.discovery.service.TaskDiscoveryService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class GuestAccessIntegrationTest {
    @Autowired private MockMvc mvc;
    @MockitoBean private TaskDiscoveryService tasks;
    @MockitoBean private PostService posts;

    @ParameterizedTest
    @ValueSource(strings = {"/tasks", "/tasks/01950000-0000-7000-8000-00000000000a",
            "/posts/01950000-0000-7000-8000-000000000014"})
    void publicReadsAcceptAnonymousRequests(String path) throws Exception {
        mvc.perform(get(path)).andExpect(status().isOk()).andExpect(jsonPath("$.code").value("SUCCESS"));
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "/posts/replied", "/posts/marked", "/users/me/profile", "/tasks/01950000-0000-7000-8000-00000000000a/reviews",
        "/users/me/tasks", "/users/me/tasks/pending", "/users/me/tasks/pending-count",
        "/users/me/frozen-tasks", "/task-applications/mine/page", "/task-drafts/page", "/content/titles?taskIds=1"
    })
    void personalReadEndpointsRequireAuthentication(String path) throws Exception {
        mvc.perform(get(path))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("AUTHENTICATION_REQUIRED"));
    }

    @Test
    void guestCannotCreateTask() throws Exception {
        mvc.perform(post("/tasks").contentType("application/json").content("{}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("AUTHENTICATION_REQUIRED"));
    }
}
