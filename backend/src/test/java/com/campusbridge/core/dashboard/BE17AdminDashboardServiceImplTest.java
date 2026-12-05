package com.campusbridge.core.dashboard;

import com.campusbridge.core.dashboard.enums.DashboardTodoType;
import com.campusbridge.core.dashboard.dto.view.CategoryCount;
import com.campusbridge.core.dashboard.dto.view.DailyCount;
import com.campusbridge.core.dashboard.dto.view.DashboardDistributionItem;
import com.campusbridge.core.dashboard.dto.view.DashboardSummary;
import com.campusbridge.core.dashboard.dto.view.DashboardTodo;
import com.campusbridge.core.dashboard.dto.view.DashboardTrend;
import com.campusbridge.core.dashboard.mapper.AdminDashboardMapper;
import com.campusbridge.core.dashboard.service.impl.AdminDashboardServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class BE17AdminDashboardServiceImplTest {

    @Mock
    private AdminDashboardMapper adminDashboardMapper;

    private AdminDashboardServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new AdminDashboardServiceImpl(adminDashboardMapper);
    }

    @Test
    void summaryAggregatesAllCounters() {
        when(adminDashboardMapper.countAllUsers()).thenReturn(120L);
        when(adminDashboardMapper.countVerifiedUsers()).thenReturn(95L);
        when(adminDashboardMapper.countAllTasks()).thenReturn(340L);
        when(adminDashboardMapper.countActiveTasks()).thenReturn(68L);
        when(adminDashboardMapper.countCompletedTasks()).thenReturn(210L);
        when(adminDashboardMapper.countAllPosts()).thenReturn(180L);
        when(adminDashboardMapper.countPendingVerifications()).thenReturn(6L);
        when(adminDashboardMapper.countPendingReports()).thenReturn(4L);
        when(adminDashboardMapper.countDisputedTasks()).thenReturn(2L);

        DashboardSummary summary = service.getSummary();

        assertThat(summary.userTotal()).isEqualTo(120L);
        assertThat(summary.verifiedUserTotal()).isEqualTo(95L);
        assertThat(summary.taskTotal()).isEqualTo(340L);
        assertThat(summary.activeTaskTotal()).isEqualTo(68L);
        assertThat(summary.completedTaskTotal()).isEqualTo(210L);
        assertThat(summary.postTotal()).isEqualTo(180L);
        assertThat(summary.pendingVerificationTotal()).isEqualTo(6L);
        assertThat(summary.pendingReportTotal()).isEqualTo(4L);
        assertThat(summary.disputedTaskTotal()).isEqualTo(2L);
        assertThat(summary.updatedAt()).isNotNull();
    }

    @Test
    void summaryFallsBackToZeroForZeroCounters() {
        when(adminDashboardMapper.countAllUsers()).thenReturn(0L);
        when(adminDashboardMapper.countVerifiedUsers()).thenReturn(0L);
        when(adminDashboardMapper.countAllTasks()).thenReturn(0L);
        when(adminDashboardMapper.countActiveTasks()).thenReturn(0L);
        when(adminDashboardMapper.countCompletedTasks()).thenReturn(0L);
        when(adminDashboardMapper.countAllPosts()).thenReturn(0L);
        when(adminDashboardMapper.countPendingVerifications()).thenReturn(0L);
        when(adminDashboardMapper.countPendingReports()).thenReturn(0L);
        when(adminDashboardMapper.countDisputedTasks()).thenReturn(0L);

        DashboardSummary summary = service.getSummary();

        assertThat(summary.userTotal()).isZero();
        assertThat(summary.verifiedUserTotal()).isZero();
        assertThat(summary.taskTotal()).isZero();
        assertThat(summary.activeTaskTotal()).isZero();
        assertThat(summary.completedTaskTotal()).isZero();
        assertThat(summary.postTotal()).isZero();
        assertThat(summary.pendingVerificationTotal()).isZero();
        assertThat(summary.pendingReportTotal()).isZero();
        assertThat(summary.disputedTaskTotal()).isZero();
    }

    @Test
    void trendsFillMissingDaysWithZeroAndClampRange() {
        LocalDate today = LocalDate.now();
        LocalDate start = today.minusDays(2);

        List<DailyCount> userRows = new ArrayList<>();
        userRows.add(row(start, 3L));
        userRows.add(row(today, 7L));

        List<DailyCount> taskRows = new ArrayList<>();
        taskRows.add(row(start, 5L));
        taskRows.add(row(start.plusDays(1), 9L));

        List<DailyCount> postRows = new ArrayList<>();
        postRows.add(row(today, 2L));

        when(adminDashboardMapper.countNewUsersByDay(any())).thenReturn(userRows);
        when(adminDashboardMapper.countNewTasksByDay(any())).thenReturn(taskRows);
        when(adminDashboardMapper.countNewPostsByDay(any())).thenReturn(postRows);

        DashboardTrend trend = service.getTrends(3);

        assertThat(trend.days()).hasSize(3);
        assertThat(trend.days().get(0))
                .isEqualTo(start.format(java.time.format.DateTimeFormatter.ofPattern("MM-dd")));
        assertThat(trend.days().get(2))
                .isEqualTo(today.format(java.time.format.DateTimeFormatter.ofPattern("MM-dd")));
        assertThat(trend.newUsers()).containsExactly(3L, 0L, 7L);
        assertThat(trend.newTasks()).containsExactly(5L, 9L, 0L);
        assertThat(trend.newPosts()).containsExactly(0L, 0L, 2L);
    }

    @Test
    void trendsClampToMaxRange() {
        when(adminDashboardMapper.countNewUsersByDay(any())).thenReturn(new ArrayList<>());
        when(adminDashboardMapper.countNewTasksByDay(any())).thenReturn(new ArrayList<>());
        when(adminDashboardMapper.countNewPostsByDay(any())).thenReturn(new ArrayList<>());

        DashboardTrend trend = service.getTrends(365);

        assertThat(trend.days()).hasSize(30);
    }

    @Test
    void distributionsReturnRawCodesAndCountsForEachDomain() {
        when(adminDashboardMapper.countTasksByStatus()).thenReturn(List.of(row("OPEN", 48L)));
        when(adminDashboardMapper.countReportsByStatus()).thenReturn(List.of(row("REJECTED", 2L)));
        when(adminDashboardMapper.countReportsByTargetType()).thenReturn(List.of(row("TASK", 12L)));

        assertThat(service.getTaskStatusStats()).containsExactly(new DashboardDistributionItem("OPEN", 48L));
        assertThat(service.getReportStatusStats()).containsExactly(new DashboardDistributionItem("REJECTED", 2L));
        assertThat(service.getReportTargetTypeStats()).containsExactly(new DashboardDistributionItem("TASK", 12L));
    }

    @Test
    void emptyDistributionDoesNotInventZeroCountRows() {
        when(adminDashboardMapper.countTasksByStatus()).thenReturn(List.of());
        assertThat(service.getTaskStatusStats()).isEmpty();
    }

    @Test
    void todosExposePendingCountsAsAdminSummary() {
        when(adminDashboardMapper.countPendingVerifications()).thenReturn(6L);
        when(adminDashboardMapper.countPendingReports()).thenReturn(4L);
        when(adminDashboardMapper.countDisputedTasks()).thenReturn(2L);

        List<DashboardTodo> todos = service.getTodos();

        assertThat(todos).hasSize(4);
        assertThat(todos.get(0).type()).isEqualTo(DashboardTodoType.VERIFICATION);
        assertThat(todos.get(0).count()).isEqualTo(6L);
        assertThat(todos.get(0).route()).isEqualTo("/admin?section=verifications");
        assertThat(todos.get(1).type()).isEqualTo(DashboardTodoType.REPORT);
        assertThat(todos.get(1).count()).isEqualTo(4L);
        assertThat(todos.get(2).type()).isEqualTo(DashboardTodoType.DISPUTED_TASK);
        assertThat(todos.get(2).count()).isEqualTo(2L);
        assertThat(todos.get(3).type()).isEqualTo(DashboardTodoType.CONTENT_REVIEW);
    }

    @Test
    void todosHandleZeroCounters() {
        when(adminDashboardMapper.countPendingVerifications()).thenReturn(0L);
        when(adminDashboardMapper.countPendingReports()).thenReturn(0L);
        when(adminDashboardMapper.countDisputedTasks()).thenReturn(0L);

        List<DashboardTodo> todos = service.getTodos();

        assertThat(todos).hasSize(4);
        assertThat(todos).allMatch((item) -> item.count() == 0L);
    }

    private CategoryCount row(String status, long count) {
        return new CategoryCount(status, count);
    }

    private DailyCount row(LocalDate day, long count) {
        return new DailyCount(day, count);
    }
}
