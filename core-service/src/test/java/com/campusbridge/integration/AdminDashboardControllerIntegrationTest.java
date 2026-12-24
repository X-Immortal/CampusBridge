package com.campusbridge.integration;

import com.campusbridge.account.enums.UserRole;
import com.campusbridge.account.security.JwtTokenIssuer;
import com.campusbridge.common.spi.ReportTarget;
import com.campusbridge.dashboard.dto.view.DashboardSummary;
import com.campusbridge.dashboard.dto.view.DashboardTodo;
import com.campusbridge.dashboard.dto.view.DashboardTrend;
import com.campusbridge.dashboard.dto.view.ReportStatusCount;
import com.campusbridge.dashboard.dto.view.ReportTargetCount;
import com.campusbridge.dashboard.dto.view.TaskStatusCount;
import com.campusbridge.dashboard.enums.DashboardTodoType;
import com.campusbridge.dashboard.service.AdminDashboardService;
import com.campusbridge.governance.enums.ReportState;
import com.campusbridge.task.enums.TaskStatus;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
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
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class AdminDashboardControllerIntegrationTest {

    private static final Long ADMIN_ID = 99L;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtTokenIssuer tokens;

    @MockitoBean
    private AdminDashboardService adminDashboardService;

    private String adminAuthHeader;

    @BeforeEach
    void setUp() {
        adminAuthHeader = "Bearer " + tokens.issueAccessToken(ADMIN_ID, UserRole.ADMIN, true, SESSION);
    }

    @Test
    void summaryReturnsAggregatedPayload() throws Exception {
        var summary = new DashboardSummary(
                120L, 95L, 340L, 68L, 210L, 180L, 6L, 4L, 7L, 2L,
                LocalDateTime.of(2026, 7, 1, 0, 30));
        when(adminDashboardService.getSummary()).thenReturn(summary);

        mockMvc.perform(get("/admin/dashboard/summary")
                        .header("Authorization", adminAuthHeader))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("SUCCESS"))
                .andExpect(jsonPath("$.data.userTotal").value(120))
                .andExpect(jsonPath("$.data.verifiedUserTotal").value(95))
                .andExpect(jsonPath("$.data.taskTotal").value(340))
                .andExpect(jsonPath("$.data.pendingVerificationTotal").value(6))
                .andExpect(jsonPath("$.data.pendingContentReviewTotal").value(7))
                .andExpect(jsonPath("$.data.updatedAt").exists());
    }

    @Test
    void trendsRespectsDaysParameter() throws Exception {
        DashboardTrend trend = new DashboardTrend(
                List.of("06-25", "06-26", "06-27"),
                List.of(3L, 5L, 2L),
                List.of(9L, 12L, 8L),
                List.of(5L, 8L, 6L));
        when(adminDashboardService.getTrends(3)).thenReturn(trend);

        mockMvc.perform(get("/admin/dashboard/trends")
                        .param("days", "3")
                        .header("Authorization", adminAuthHeader))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("SUCCESS"))
                .andExpect(jsonPath("$.data.days[0]").value("06-25"))
                .andExpect(jsonPath("$.data.newUsers[2]").value(2))
                .andExpect(jsonPath("$.data.newTasks[0]").value(9));
    }

    @ParameterizedTest
    @ValueSource(strings = {"0", "31"})
    void trendsRejectsDaysOutsideTheRange(String days) throws Exception {
        mockMvc.perform(get("/admin/dashboard/trends").param("days", days)
                        .header("Authorization", adminAuthHeader))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("days"));
    }

    @Test
    void trendsDefaultsToSevenDaysWhenParameterMissing() throws Exception {
        DashboardTrend trend = new DashboardTrend(
                List.of("06-25", "06-26", "06-27", "06-28", "06-29", "06-30", "07-01"),
                List.of(3L, 5L, 2L, 4L, 7L, 6L, 4L),
                List.of(9L, 12L, 8L, 15L, 18L, 13L, 11L),
                List.of(5L, 8L, 6L, 7L, 11L, 9L, 10L));
        when(adminDashboardService.getTrends(7)).thenReturn(trend);

        mockMvc.perform(get("/admin/dashboard/trends")
                        .header("Authorization", adminAuthHeader))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.days.length()").value(7));
    }

    @Test
    void taskStatusStatsReturnsDistributionList() throws Exception {
        List<TaskStatusCount> stats = List.of(
                new TaskStatusCount(TaskStatus.OPEN, 48L),
                new TaskStatusCount(TaskStatus.COMPLETED, 210L));
        when(adminDashboardService.getTaskStatusStats()).thenReturn(stats);

        mockMvc.perform(get("/admin/dashboard/task-status")
                        .header("Authorization", adminAuthHeader))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("SUCCESS"))
                .andExpect(jsonPath("$.data[0].code").value("OPEN"))
                .andExpect(jsonPath("$.data[0].label").doesNotExist())
                .andExpect(jsonPath("$.data[1].count").value(210));
    }

    @Test
    void reportStatusAndTargetTypeEndpointsReturnLists() throws Exception {
        when(adminDashboardService.getReportStatusStats()).thenReturn(List.of(
                new ReportStatusCount(ReportState.PENDING, 4L)));
        when(adminDashboardService.getReportTargetTypeStats()).thenReturn(List.of(
                new ReportTargetCount(ReportTarget.TASK, 12L)));

        mockMvc.perform(get("/admin/dashboard/report-status")
                        .header("Authorization", adminAuthHeader))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].code").value("PENDING"));

        mockMvc.perform(get("/admin/dashboard/report-target-type")
                        .header("Authorization", adminAuthHeader))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].code").value("TASK"))
                .andExpect(jsonPath("$.data[0].label").doesNotExist());
    }

    @Test
    void todosReturnsPendingAdminSummary() throws Exception {
        List<DashboardTodo> todos = List.of(
                new DashboardTodo(DashboardTodoType.VERIFICATION, "待认证申请", 6L, "/admin?section=verifications"),
                new DashboardTodo(DashboardTodoType.REPORT, "待处理举报", 4L, "/admin?section=reports"),
                new DashboardTodo(DashboardTodoType.DISPUTED_TASK, "争议任务", 2L, "/admin?section=disputes"),
                new DashboardTodo(DashboardTodoType.CONTENT_REVIEW, "待审核内容", 7L, "/admin?section=content-reviews"));
        when(adminDashboardService.getTodos()).thenReturn(todos);

        mockMvc.perform(get("/admin/dashboard/todos")
                        .header("Authorization", adminAuthHeader))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("SUCCESS"))
                .andExpect(jsonPath("$.data.length()").value(4))
                .andExpect(jsonPath("$.data[0].type").value("VERIFICATION"))
                .andExpect(jsonPath("$.data[0].count").value(6))
                .andExpect(jsonPath("$.data[1].route").value("/admin?section=reports"));
    }

    @Test
    void adminEndpointRejectsMissingToken() throws Exception {
        mockMvc.perform(get("/admin/dashboard/summary"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("AUTHENTICATION_REQUIRED"));
    }

    @Test
    void adminEndpointRejectsNonAdminRole() throws Exception {
        String userToken = "Bearer " + tokens.issueAccessToken(ADMIN_ID, UserRole.USER, true, SESSION);

        mockMvc.perform(get("/admin/dashboard/summary")
                        .header("Authorization", userToken))
                .andExpect(status().isForbidden());
    }
}
