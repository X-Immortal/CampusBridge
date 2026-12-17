package com.campusbridge.dashboard.controller;

import org.springframework.security.access.prepost.PreAuthorize;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import com.campusbridge.common.web.ApiResponse;
import com.campusbridge.dashboard.dto.view.DashboardSummary;
import com.campusbridge.dashboard.dto.view.DashboardTodo;
import com.campusbridge.dashboard.dto.view.DashboardTrend;
import com.campusbridge.dashboard.dto.view.ReportStatusCount;
import com.campusbridge.dashboard.dto.view.ReportTargetCount;
import com.campusbridge.dashboard.dto.view.TaskStatusCount;
import com.campusbridge.dashboard.service.AdminDashboardService;
import lombok.RequiredArgsConstructor;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Max;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Tag(name = "运营看板")
@RestController
@PreAuthorize("hasRole('ADMIN')")
@RequestMapping("/admin/dashboard")
@RequiredArgsConstructor
public class AdminDashboardController {

    private final AdminDashboardService adminDashboardService;

    @GetMapping("/summary")
    @Operation(summary = "查询全站运营汇总")
    public ApiResponse<DashboardSummary> summary() {
        return ApiResponse.success(adminDashboardService.getSummary());
    }

    @GetMapping("/trends")
    @Operation(summary = "查询近期用户与内容趋势")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", useReturnTypeSchema = true)
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400")
    public ApiResponse<DashboardTrend> trends(@RequestParam(defaultValue = "7") @Min(1) @Max(30) int days) {
        return ApiResponse.success(adminDashboardService.getTrends(days));
    }

    @GetMapping("/task-status")
    @Operation(summary = "查询任务状态分布")
    public ApiResponse<List<TaskStatusCount>> taskStatus() {
        return ApiResponse.success(adminDashboardService.getTaskStatusStats());
    }

    @GetMapping("/report-status")
    @Operation(summary = "查询举报状态分布")
    public ApiResponse<List<ReportStatusCount>> reportStatus() {
        return ApiResponse.success(adminDashboardService.getReportStatusStats());
    }

    @GetMapping("/report-target-type")
    @Operation(summary = "查询举报目标分布")
    public ApiResponse<List<ReportTargetCount>> reportTargetType() {
        return ApiResponse.success(adminDashboardService.getReportTargetTypeStats());
    }

    @GetMapping("/todos")
    @Operation(summary = "查询管理员待办")
    public ApiResponse<List<DashboardTodo>> todos() {
        return ApiResponse.success(adminDashboardService.getTodos());
    }
}
