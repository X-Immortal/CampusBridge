package com.campusbridge.dashboard;

import com.campusbridge.dashboard.dto.view.DailyCount;
import com.campusbridge.dashboard.dto.view.DashboardSummary;
import com.campusbridge.dashboard.dto.view.DashboardTodo;
import com.campusbridge.dashboard.dto.view.DashboardTrend;
import com.campusbridge.dashboard.enums.DashboardTodoType;
import com.campusbridge.dashboard.mapper.AdminDashboardMapper;
import com.campusbridge.dashboard.service.impl.AdminDashboardServiceImpl;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AdminDashboardServiceTest {

    @Mock
    private AdminDashboardMapper mapper;

    private AdminDashboardServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new AdminDashboardServiceImpl(mapper);
    }

    @Test
    void summaryAggregatesAllCounters() {
        when(mapper.countAllUsers()).thenReturn(120L);
        when(mapper.countVerifiedUsers()).thenReturn(95L);
        when(mapper.countAllTasks()).thenReturn(340L);
        when(mapper.countActiveTasks()).thenReturn(68L);
        when(mapper.countCompletedTasks()).thenReturn(210L);
        when(mapper.countAllPosts()).thenReturn(180L);
        pendingCounts(6L, 4L, 3L, 2L);

        var summary = service.getSummary();
        assertThat(summary.updatedAt()).isNotNull();
        assertThat(summary).isEqualTo(new DashboardSummary(
                120L, 95L, 340L, 68L, 210L, 180L, 6L, 4L, 3L, 2L, summary.updatedAt()));
    }

    @Test
    void trendsStartAtTheRequestedDayAndFillGapsWithZero() {
        LocalDate today = LocalDate.now();
        LocalDate start = today.minusDays(2);
        var from = start.atStartOfDay();
        when(mapper.countNewUsersByDay(from)).thenReturn(List.of(new DailyCount(start, 3L), new DailyCount(today, 7L)));
        when(mapper.countNewTasksByDay(from)).thenReturn(List.of(
                new DailyCount(start, 5L), new DailyCount(start.plusDays(1), 9L)));
        when(mapper.countNewPostsByDay(from)).thenReturn(List.of(new DailyCount(today, 2L)));

        var day = DateTimeFormatter.ofPattern("MM-dd");
        assertThat(service.getTrends(3)).isEqualTo(new DashboardTrend(
                List.of(start.format(day), start.plusDays(1).format(day), today.format(day)),
                List.of(3L, 0L, 7L), List.of(5L, 9L, 0L), List.of(0L, 0L, 2L)));
    }

    @Test
    void todosLinkEachCountToItsAdminSection() {
        pendingCounts(6L, 4L, 3L, 2L);
        assertThat(service.getTodos()).extracting(DashboardTodo::type, DashboardTodo::count, DashboardTodo::route)
                .containsExactly(
                        tuple(DashboardTodoType.VERIFICATION, 6L, "/admin?section=verifications"),
                        tuple(DashboardTodoType.REPORT, 4L, "/admin?section=reports"),
                        tuple(DashboardTodoType.DISPUTED_TASK, 2L, "/admin?section=disputes"),
                        tuple(DashboardTodoType.CONTENT_REVIEW, 3L, "/admin?section=content-reviews"));
    }

    private void pendingCounts(long verifications, long reports, long reviews, long disputes) {
        when(mapper.countPendingVerifications()).thenReturn(verifications);
        when(mapper.countPendingReports()).thenReturn(reports);
        when(mapper.countPendingContentReviews()).thenReturn(reviews);
        when(mapper.countDisputedTasks()).thenReturn(disputes);
    }
}
