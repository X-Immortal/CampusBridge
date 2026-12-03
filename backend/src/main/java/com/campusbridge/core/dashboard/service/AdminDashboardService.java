package com.campusbridge.core.dashboard.service;

import com.campusbridge.core.dashboard.dto.view.DashboardDistributionItem;
import com.campusbridge.core.dashboard.dto.view.DashboardSummary;
import com.campusbridge.core.dashboard.dto.view.DashboardTodo;
import com.campusbridge.core.dashboard.dto.view.DashboardTrend;

import java.util.List;

public interface AdminDashboardService {

    DashboardSummary getSummary();

    DashboardTrend getTrends(int days);

    List<DashboardDistributionItem> getTaskStatusStats();

    List<DashboardDistributionItem> getReportStatusStats();

    List<DashboardDistributionItem> getReportTargetTypeStats();

    List<DashboardTodo> getTodos();
}
