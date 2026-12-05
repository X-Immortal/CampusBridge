package com.campusbridge.core.dashboard.controller;

import org.springframework.security.access.prepost.PreAuthorize;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import com.campusbridge.core.common.ApiResponse;
import com.campusbridge.core.dashboard.dto.view.DashboardDistributionItem;
import com.campusbridge.core.dashboard.dto.view.DashboardSummary;
import com.campusbridge.core.dashboard.dto.view.DashboardTodo;
import com.campusbridge.core.dashboard.dto.view.DashboardTrend;
import com.campusbridge.core.dashboard.service.AdminDashboardService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Tag(name = "运营看板")
@RestController
@PreAuthorize("hasRole('ADMIN')")
@RequestMapping("/api/v1/admin/dashboard")
@RequiredArgsConstructor
public class AdminDashboardController {

    private static final int MIN_DAYS = 1;
    private static final int MAX_DAYS = 30;
    private static final int DEFAULT_DAYS = 7;

    private final AdminDashboardService adminDashboardService;

    @GetMapping("/summary")
    @Operation(summary = "查询全站运营汇总")
    public ApiResponse<DashboardSummary> summary() {
        return ApiResponse.success(adminDashboardService.getSummary());
    }

    @GetMapping("/trends")
    @Operation(summary = "查询近期用户与内容趋势")
    public ApiResponse<DashboardTrend> trends(@RequestParam(defaultValue = "7") Integer days) {
        return ApiResponse.success(adminDashboardService.getTrends(normalizeDays(days)));
    }

    @GetMapping("/task-status")
    @Operation(summary = "查询任务状态分布")
    public ApiResponse<List<DashboardDistributionItem>> taskStatus() {
        return ApiResponse.success(adminDashboardService.getTaskStatusStats());
    }

    @GetMapping("/report-status")
    @Operation(summary = "查询举报状态分布")
    public ApiResponse<List<DashboardDistributionItem>> reportStatus() {
        return ApiResponse.success(adminDashboardService.getReportStatusStats());
    }

    @GetMapping("/report-target-type")
    @Operation(summary = "查询举报目标分布")
    public ApiResponse<List<DashboardDistributionItem>> reportTargetType() {
        return ApiResponse.success(adminDashboardService.getReportTargetTypeStats());
    }

    @GetMapping("/todos")
    @Operation(summary = "查询管理员待办")
    public ApiResponse<List<DashboardTodo>> todos() {
        return ApiResponse.success(adminDashboardService.getTodos());
    }

    private int normalizeDays(Integer days) {
        if (days == null) {
            return DEFAULT_DAYS;
        }
        if (days < MIN_DAYS) {
            return MIN_DAYS;
        }
        if (days > MAX_DAYS) {
            return MAX_DAYS;
        }
        return days;
    }
}
