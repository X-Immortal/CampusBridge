package com.campusbridge.integration;

import com.campusbridge.account.enums.UserRole;
import com.campusbridge.account.security.JwtTokenIssuer;
import com.campusbridge.common.enums.Campus;
import com.campusbridge.common.page.PagedResult;
import com.campusbridge.community.service.PostService;
import com.campusbridge.review.service.ReviewService;
import com.campusbridge.task.dto.query.TaskQuery;
import com.campusbridge.task.dto.view.TaskView;
import com.campusbridge.task.enums.RewardType;
import com.campusbridge.task.enums.TaskStatus;
import com.campusbridge.task.service.TaskService;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.LocalDateTime;
import java.util.List;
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

import static com.campusbridge.support.TestCaller.SESSION;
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
class GuestAccessIntegrationTest {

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
    private com.campusbridge.task.service.TaskReadService records;

    @MockitoBean
    private PostService postService;

    @MockitoBean
    private ReviewService reviews;

    private String userToken() {
        return "Bearer " + tokens.issueAccessToken(USER_ID, UserRole.USER, true, SESSION);
    }

    private TaskView publicTask() {
        return new TaskView(TASK_ID, REQUESTER_ID, 999L, null, null, "已选帮助者", null, null,
                "帮取快递", "从快递点取一个包裹", Campus.仙林, "南门", null, null, null, RewardType.ONLINE, null, 10, null,
                true, null, TaskStatus.OPEN, null, LocalDateTime.now(), null, null, null, null, null, null);
    }

    @Test
    void workspaceRequiresAnAuthenticatedUser() throws Exception {
        mockMvc.perform(get("/users/me/tasks")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/users/me/tasks/pending")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/tasks/10/reviews")).andExpect(status().isUnauthorized());
    }

    @Test
    void guestCanListTasksWithoutToken() throws Exception {
        when(taskService.listTasks(any(TaskQuery.class), isNull()))
                .thenReturn(new PagedResult<>(List.of(), 1, 20, 0L));

        mockMvc.perform(get("/tasks"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("SUCCESS"));
    }

    @Test
    void guestCanReadTaskDetailButSensitiveFieldsAreMasked() throws Exception {
        when(taskService.getTaskDetail(eq(TASK_ID), isNull()))
                .thenReturn(publicTask());

        mockMvc.perform(get("/tasks/" + TASK_ID))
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

        mockMvc.perform(get("/tasks/" + TASK_ID)
                        .header("Authorization", userToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("SUCCESS"))
                .andExpect(jsonPath("$.data.id").value(TASK_ID))
                .andExpect(jsonPath("$.data.providerName").value("已选帮助者"));
    }

    @Test
    void guestCanReadPostDetail() throws Exception {
        when(postService.detail(eq(POST_ID), isNull(), eq(false))).thenReturn(null);

        mockMvc.perform(get("/posts/" + POST_ID))
                .andExpect(status().isOk());
    }

    @Test
    void guestCannotCreateTask() throws Exception {
        mockMvc.perform(post("/tasks")
                        .contentType("application/json")
                        .content("{\"title\":\"test\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("AUTHENTICATION_REQUIRED"));
    }

    @Test
    void guestCannotAccessMyAccount() throws Exception {
        mockMvc.perform(get("/users/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("AUTHENTICATION_REQUIRED"));
    }
    @ParameterizedTest
    @ValueSource(strings = {"/posts/replied", "/posts/marked", "/users/me/profile"})
    void personalReadEndpointsRequireAuthentication(String path) throws Exception {
        mockMvc.perform(get(path))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("AUTHENTICATION_REQUIRED"));
    }
}
