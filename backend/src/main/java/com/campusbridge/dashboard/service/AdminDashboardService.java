package com.campusbridge.dashboard.service;

import com.campusbridge.dashboard.dto.view.DashboardDistributionItem;
import com.campusbridge.dashboard.dto.view.DashboardSummary;
import com.campusbridge.dashboard.dto.view.DashboardTodo;
import com.campusbridge.dashboard.dto.view.DashboardTrend;

import java.util.List;

public interface AdminDashboardService {

    DashboardSummary getSummary();

    DashboardTrend getTrends(int days);

    List<DashboardDistributionItem> getTaskStatusStats();

    List<DashboardDistributionItem> getReportStatusStats();

    List<DashboardDistributionItem> getReportTargetTypeStats();

    List<DashboardTodo> getTodos();
}
