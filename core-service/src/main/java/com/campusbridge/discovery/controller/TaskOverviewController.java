package com.campusbridge.discovery.controller;

import com.campusbridge.account.security.UserPrincipal;
import com.campusbridge.common.page.PageQuery;
import com.campusbridge.common.page.PagedResult;
import com.campusbridge.common.web.ApiResponse;
import com.campusbridge.task.dto.view.TaskOverviewItem;
import com.campusbridge.task.enums.TaskOverviewSection;
import com.campusbridge.task.service.TaskService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "任务与履约")
@RestController
@RequestMapping("/users/me/tasks")
@RequiredArgsConstructor
public class TaskOverviewController {
    private final TaskService tasks;

    @GetMapping("/pending-count")
    @Operation(summary = "查询本人待处理任务数")
    public ApiResponse<Long> pendingTaskCount(
            @Parameter(hidden = true) @AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.success(tasks.pendingCount(principal.getUserId()));
    }

    @GetMapping("/overview")
    @Operation(summary = "分页查看本人待处理任务或最近进展")
    public ApiResponse<PagedResult<TaskOverviewItem>> taskOverview(
            @Parameter(hidden = true) @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(defaultValue = "PENDING") TaskOverviewSection section,
            @Valid @ModelAttribute PageQuery query) {
        return ApiResponse.success(tasks.overview(principal.getUserId(), section, query));
    }
}
