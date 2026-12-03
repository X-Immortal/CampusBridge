package com.campusbridge.core.service;

import com.campusbridge.core.dto.view.DashboardDistributionItem;
import com.campusbridge.core.dto.view.DashboardSummary;
import com.campusbridge.core.dto.view.DashboardTodo;
import com.campusbridge.core.dto.view.DashboardTrend;

import java.util.List;

public interface AdminDashboardService {

    DashboardSummary getSummary();

    DashboardTrend getTrends(int days);

    List<DashboardDistributionItem> getTaskStatusStats();

    List<DashboardDistributionItem> getReportStatusStats();

    List<DashboardDistributionItem> getReportTargetTypeStats();

    List<DashboardTodo> getTodos();
}
