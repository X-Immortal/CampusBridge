package com.campusbridge.core.integration;

import com.campusbridge.core.task.dto.query.TaskQuery;
import com.campusbridge.core.common.PagedResult;
import com.campusbridge.core.task.dto.view.TaskView;
import com.campusbridge.core.task.enums.RewardType;
import com.campusbridge.core.task.enums.TaskStatus;
import com.campusbridge.core.account.enums.UserRole;
import com.campusbridge.core.community.service.PostService;
import com.campusbridge.core.review.service.ReviewService;
import com.campusbridge.core.task.service.TaskService;
import com.campusbridge.core.account.security.JwtTokenIssuer;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Integration tests covering guest (anonymous) access.
 * Verifies that:
 *  - public read endpoints accept requests without a JWT
 *  - sensitive fields are masked when the caller is anonymous
 *  - write endpoints and protected reads still require authentication
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class GuestAccessIntegrationTest extends AuthenticatedSessionFixture {

    private static final Long REQUESTER_ID = 100L;
    private static final Long TASK_ID = 10L;
    private static final Long POST_ID = 20L;
    private static final Long USER_ID = 30L;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JwtTokenIssuer tokens;

    @MockitoBean
    private TaskService taskService;

    @MockitoBean
    private PostService postService;

    @MockitoBean
    private ReviewService reviews;

    private String userToken() {
        return "Bearer " + tokens.issueAccessToken(USER_ID, UserRole.USER, true, SESSION);
    }

    private TaskView publicTask() {
        return new TaskView(TASK_ID, REQUESTER_ID, 999L, null, null, "已选帮助者", null, null,
                "帮取快递", "从快递点取一个包裹", "仙林校区", "南门", null, null, RewardType.POINTS, null, 10, null,
                true, null, TaskStatus.OPEN, null, LocalDateTime.now());
    }

    @Test
    void workspaceRequiresAnAuthenticatedUser() throws Exception {
        mockMvc.perform(get("/api/v1/users/me/tasks")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/users/me/fulfillments")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/tasks/10/fulfillments")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/fulfillments/10")).andExpect(status().isUnauthorized());
    }

    @Test
    void guestCanListTasksWithoutToken() throws Exception {
        when(taskService.listTasks(any(TaskQuery.class), isNull()))
                .thenReturn(new PagedResult<>(List.of(), 1, 20, 0L));

        mockMvc.perform(get("/api/v1/tasks"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("SUCCESS"));
    }

    @Test
    void guestCanReadTaskDetailButSensitiveFieldsAreMasked() throws Exception {
        when(taskService.getTaskDetail(eq(TASK_ID), isNull()))
                .thenReturn(publicTask());

        mockMvc.perform(get("/api/v1/tasks/" + TASK_ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("SUCCESS"))
                .andExpect(jsonPath("$.data.id").value(TASK_ID))
                .andExpect(jsonPath("$.data.title").value("帮取快递"))
                .andExpect(jsonPath("$.data.providerName").value("已选帮助者"))
                .andExpect(jsonPath("$.data.providerId").value(999))
                .andExpect(jsonPath("$.data.routeHint").doesNotExist())
                .andExpect(jsonPath("$.data.sensitiveReason").doesNotExist());
    }

    @Test
    void authenticatedUserSeesCurrentProvider() throws Exception {
        when(taskService.getTaskDetail(eq(TASK_ID), eq(USER_ID)))
                .thenReturn(publicTask());

        mockMvc.perform(get("/api/v1/tasks/" + TASK_ID)
                        .header("Authorization", userToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("SUCCESS"))
                .andExpect(jsonPath("$.data.id").value(TASK_ID))
                .andExpect(jsonPath("$.data.providerName").value("已选帮助者"));
    }

    @Test
    void guestCanReadPostDetail() throws Exception {
        when(postService.detail(eq(POST_ID), isNull(), eq(false))).thenReturn(null);

        mockMvc.perform(get("/api/v1/posts/" + POST_ID))
                .andExpect(status().isOk());
    }

    @Test
    void guestCannotCreateTask() throws Exception {
        mockMvc.perform(post("/api/v1/tasks")
                        .contentType("application/json")
                        .content("{\"title\":\"test\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("AUTHENTICATION_REQUIRED"));
    }

    @Test
    void guestCannotAccessMyAccount() throws Exception {
        mockMvc.perform(get("/api/v1/users/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("AUTHENTICATION_REQUIRED"));
    }
    @ParameterizedTest
    @ValueSource(strings = {"/api/v1/posts/replied", "/api/v1/posts/marked", "/api/v1/users/me/profile"})
    void personalReadEndpointsRequireAuthentication(String path) throws Exception {
        mockMvc.perform(get(path))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("AUTHENTICATION_REQUIRED"));
    }

}
