package com.campusbridge.dashboard.service;

import com.campusbridge.dashboard.dto.view.DashboardSummary;
import com.campusbridge.dashboard.dto.view.DashboardTodo;
import com.campusbridge.dashboard.dto.view.DashboardTrend;
import com.campusbridge.dashboard.dto.view.ReportStatusCount;
import com.campusbridge.dashboard.dto.view.ReportTargetCount;
import com.campusbridge.dashboard.dto.view.TaskStatusCount;

import java.util.List;

public interface AdminDashboardService {

    DashboardSummary getSummary();

    DashboardTrend getTrends(int days);

    List<TaskStatusCount> getTaskStatusStats();

    List<ReportStatusCount> getReportStatusStats();

    List<ReportTargetCount> getReportTargetTypeStats();

    List<DashboardTodo> getTodos();
}
