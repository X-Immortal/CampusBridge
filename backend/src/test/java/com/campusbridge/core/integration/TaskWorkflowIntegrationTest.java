package com.campusbridge.core.integration;

import com.campusbridge.core.review.dto.request.CreateReviewRequest;
import com.campusbridge.core.task.dto.request.CreateTaskApplicationRequest;
import com.campusbridge.core.task.dto.request.CreateTaskRequest;
import com.campusbridge.core.task.dto.request.SubmitCompletionRequest;
import com.campusbridge.core.task.dto.request.TaskStatusTransitionRequest;
import com.campusbridge.core.task.dto.view.TaskView;
import com.campusbridge.core.task.entity.CompletionProof;
import com.campusbridge.core.review.entity.Review;
import com.campusbridge.core.task.entity.TaskApplication;
import com.campusbridge.core.account.entity.User;
import com.campusbridge.core.task.enums.ApplicationStatus;
import com.campusbridge.core.task.enums.RewardType;
import com.campusbridge.core.task.enums.TaskStatus;
import com.campusbridge.core.account.enums.UserRole;
import com.campusbridge.core.account.mapper.UserMapper;
import com.campusbridge.core.task.service.CompletionService;
import com.campusbridge.core.review.service.ReviewService;
import com.campusbridge.core.task.service.TaskApplicationService;
import com.campusbridge.core.task.service.TaskService;
import com.campusbridge.core.account.security.JwtTokenIssuer;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Controller-layer integration tests for core task workflow.
 * Services are mocked so no database schema is required.
 * Real JWT tokens are generated via JwtTokenIssuer to pass security filter validation.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class TaskWorkflowIntegrationTest extends AuthenticatedSessionFixture {

    private static final Long REQUESTER_ID = 100L;
    private static final Long PROVIDER_ID = 200L;
    private static final Long TASK_ID = 10L;
    private static final Long APPLICATION_ID = 501L;
    private static final Long PROOF_ID = 601L;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JwtTokenIssuer tokens;

    @MockitoBean
    private UserMapper userMapper;

    @MockitoBean
    private TaskService taskService;

    @MockitoBean
    private TaskApplicationService taskApplicationService;

    @MockitoBean
    private CompletionService completionService;

    @MockitoBean
    private ReviewService reviewService;

    private String requesterToken;
    private String providerToken;

    @BeforeEach
    void setUp() {
        for (Long id : new Long[]{REQUESTER_ID, PROVIDER_ID}) {
            User user = new User();
            user.setId(id);
            user.setRole(UserRole.USER);
            user.setEnabled(1);
            when(userMapper.selectSessionIdentity(id)).thenReturn(user);
        }
        requesterToken = "Bearer " + tokens.issueAccessToken(REQUESTER_ID, UserRole.USER, SESSION);
        providerToken = "Bearer " + tokens.issueAccessToken(PROVIDER_ID, UserRole.USER, SESSION);
    }

    // ==================== Normal Flow ====================

    @Test
    void fullTaskWorkflowPublishApplyAcceptStartCompleteReview() throws Exception {
        // Mock task creation
        when(taskService.createTask(eq(REQUESTER_ID), any(CreateTaskRequest.class)))
                .thenReturn(openTask());

        // Mock application creation
        when(taskApplicationService.createApplication(eq(PROVIDER_ID), eq(TASK_ID),
                any(CreateTaskApplicationRequest.class)))
                .thenReturn(pendingApplication());

        // Mock list applications
        when(taskApplicationService.listApplications(eq(REQUESTER_ID), eq(TASK_ID)))
                .thenReturn(Collections.emptyList());

        // Mock accept application
        when(taskApplicationService.acceptApplication(eq(REQUESTER_ID), eq(TASK_ID), eq(APPLICATION_ID)))
                .thenReturn(acceptedApplication());

        // Mock status transition: START → IN_PROGRESS
        when(taskService.transitionTaskStatus(eq(PROVIDER_ID), eq(TASK_ID),
                any(TaskStatusTransitionRequest.class)))
                .thenReturn(taskWithStatus(TaskStatus.IN_PROGRESS));

        // Mock completion proof
        CompletionProof proof = new CompletionProof();
        proof.setId(PROOF_ID);
        proof.setTaskId(TASK_ID);
        proof.setSubmitterId(PROVIDER_ID);
        when(completionService.submitCompletionProof(eq(PROVIDER_ID), eq(TASK_ID),
                any(SubmitCompletionRequest.class)))
                .thenReturn(proof);

        // Mock review
        when(reviewService.createReview(any(Long.class), any(Long.class),
                any(CreateReviewRequest.class)))
                .thenReturn(new Review());

        // Step 1: Publish task
        publishTask("帮取快递包裹", "在校门口快递点取一个包裹送到宿舍楼下");

        // Step 2: Provider applies
        mockMvc.perform(post("/api/v1/tasks/" + TASK_ID + "/applications")
                        .header("Authorization", providerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(mapOf(
                                "message", "我经常取快递，可以帮忙"))))
                .andExpect(status().isCreated());

        // Step 3: Requester views applications
        mockMvc.perform(get("/api/v1/tasks/" + TASK_ID + "/applications")
                        .header("Authorization", requesterToken))
                .andExpect(status().isOk());

        // Step 4: Requester accepts application
        mockMvc.perform(post("/api/v1/tasks/" + TASK_ID + "/applications/" + APPLICATION_ID + "/accept")
                        .header("Authorization", requesterToken))
                .andExpect(status().isOk());

        // Step 5: Provider starts task
        mockMvc.perform(post("/api/v1/tasks/" + TASK_ID + "/status-transitions")
                        .header("Authorization", providerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(mapOf("action", "START"))))
                .andExpect(status().isOk());

        // Step 6: Provider submits completion proof
        mockMvc.perform(post("/api/v1/tasks/" + TASK_ID + "/completion")
                        .header("Authorization", providerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(mapOf(
                                "description", "已取到包裹并送到宿舍楼下"))))
                .andExpect(status().isOk());

        // Step 7: Requester confirms completion
        mockMvc.perform(post("/api/v1/tasks/" + TASK_ID + "/completion/confirm")
                        .header("Authorization", requesterToken))
                .andExpect(status().isOk());

        // Step 8: Reviews
        mockMvc.perform(post("/api/v1/tasks/" + TASK_ID + "/reviews")
                        .header("Authorization", requesterToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(mapOf(
                                "revieweeId", PROVIDER_ID,
                                "rating", 5,
                                "comment", "非常靠谱，速度快！"))))
                .andExpect(status().isCreated());
    }

    // ==================== Abnormal Flow 1 ====================

    @Test
    void unauthenticatedAccessToProtectedEndpointsReturns401() throws Exception {
        mockMvc.perform(post("/api/v1/tasks")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(mapOf("title", "test"))))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/v1/tasks/" + TASK_ID + "/applications")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(mapOf("message", "x"))))
                .andExpect(status().isUnauthorized());
    }

    // ==================== Abnormal Flow 2 ====================

    @Test
    void invalidStateTransitionOnOpenTaskReturnsConflict() throws Exception {
        when(taskService.createTask(eq(REQUESTER_ID), any(CreateTaskRequest.class)))
                .thenReturn(openTask());

        publishTask("测试状态流转", "测试非法流转拒绝");

        // START on OPEN task → service throws
        when(taskService.transitionTaskStatus(eq(PROVIDER_ID), eq(TASK_ID),
                any(TaskStatusTransitionRequest.class)))
                .thenThrow(new com.campusbridge.core.common.BusinessException(
                        com.campusbridge.core.common.ErrorCode.TASK_002_INVALID_STATUS_TRANSITION,
                        "非法状态流转"));

        mockMvc.perform(post("/api/v1/tasks/" + TASK_ID + "/status-transitions")
                        .header("Authorization", providerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(mapOf("action", "START"))))
                .andExpect(status().isConflict());
    }

    // ==================== Abnormal Flow 3 ====================

    @Test
    void duplicateApplicationIsRejected() throws Exception {
        when(taskService.createTask(eq(REQUESTER_ID), any(CreateTaskRequest.class)))
                .thenReturn(openTask());

        // First application succeeds
        when(taskApplicationService.createApplication(eq(PROVIDER_ID), eq(TASK_ID),
                any(CreateTaskApplicationRequest.class)))
                .thenReturn(pendingApplication());

        publishTask("禁止重复接单测试", "测试重复接单被拒");

        mockMvc.perform(post("/api/v1/tasks/" + TASK_ID + "/applications")
                        .header("Authorization", providerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(mapOf("message", "申请接单"))))
                .andExpect(status().isCreated());

        // Second application → service throws
        when(taskApplicationService.createApplication(eq(PROVIDER_ID), eq(TASK_ID),
                any(CreateTaskApplicationRequest.class)))
                .thenThrow(new com.campusbridge.core.common.BusinessException(
                        com.campusbridge.core.common.ErrorCode.TASK_007_ALREADY_APPLIED,
                        "你已经申请过这个任务"));

        mockMvc.perform(post("/api/v1/tasks/" + TASK_ID + "/applications")
                        .header("Authorization", providerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(mapOf("message", "申请接单"))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("TASK_007_ALREADY_APPLIED"));
    }

    // ==================== Helpers ====================

    private void publishTask(String title, String description) throws Exception {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("category", "ERRAND");
        body.put("title", title);
        body.put("description", description);
        body.put("campus", "仙林校区");
        body.put("location", "图书馆");
        body.put("deadline", LocalDateTime.now().plusDays(1).toString());
        body.put("rewardType", "POINTS");
        body.put("rewardAmount", 10);
        body.put("completionStandard", "按要求完成并拍照确认");
        body.put("requiresProof", false);
        body.put("onlyInAppContact", true);

        mockMvc.perform(post("/api/v1/tasks")
                        .header("Authorization", requesterToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isCreated());
    }

    private TaskView openTask() {
        TaskView task = new TaskView();
        task.setId(TASK_ID);
        task.setRequesterId(REQUESTER_ID);
        task.setStatus(TaskStatus.OPEN);
        task.setRewardType(RewardType.POINTS);
        task.setRewardAmount(20);
        task.setUpdatedAt(LocalDateTime.now());
        return task;
    }

    private TaskView taskWithStatus(TaskStatus status) {
        TaskView task = openTask();
        task.setStatus(status);
        return task;
    }

    private TaskApplication pendingApplication() {
        TaskApplication app = new TaskApplication();
        app.setId(APPLICATION_ID);
        app.setTaskId(TASK_ID);
        app.setApplicantId(PROVIDER_ID);
        app.setStatus(ApplicationStatus.PENDING);
        return app;
    }

    private TaskApplication acceptedApplication() {
        TaskApplication app = pendingApplication();
        app.setStatus(ApplicationStatus.ACCEPTED);
        return app;
    }

    @SafeVarargs
    private static <K, V> Map<K, V> mapOf(Object... entries) {
        Map<K, V> map = new LinkedHashMap<>();
        for (int i = 0; i < entries.length; i += 2) {
            @SuppressWarnings("unchecked")
            K key = (K) entries[i];
            @SuppressWarnings("unchecked")
            V value = (V) entries[i + 1];
            map.put(key, value);
        }
        return map;
    }
}
