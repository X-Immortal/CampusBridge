package com.campusbridge.discovery.controller;

import com.campusbridge.account.security.UserPrincipal;
import com.campusbridge.common.page.PagedResult;
import com.campusbridge.common.web.ApiResponse;
import com.campusbridge.discovery.dto.view.MyTaskApplicationView;
import com.campusbridge.discovery.dto.view.TaskCandidateView;
import com.campusbridge.discovery.dto.view.TaskDetailView;
import com.campusbridge.discovery.dto.view.TaskListItemView;
import com.campusbridge.discovery.service.TaskDiscoveryService;
import com.campusbridge.task.dto.query.MyApplicationQuery;
import com.campusbridge.task.dto.query.MyTaskQuery;
import com.campusbridge.task.dto.query.TaskQuery;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class TaskDiscoveryController {
    private final TaskDiscoveryService tasks;

    @Tag(name = "任务与履约")
    @GetMapping("/tasks")
    @Operation(summary = "查询公开招募任务")
    public ApiResponse<PagedResult<TaskListItemView>> listTasks(
            @Parameter(hidden = true) @AuthenticationPrincipal UserPrincipal principal,
            @Valid @ModelAttribute TaskQuery query) {
        Long viewer = principal == null ? null : principal.getUserId();
        return ApiResponse.success(tasks.listTasks(query, viewer));
    }

    @Tag(name = "任务与履约")
    @GetMapping("/users/me/tasks")
    @Operation(summary = "查询个人任务工作台")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", useReturnTypeSchema = true)
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400")
    public ApiResponse<PagedResult<TaskListItemView>> listMyTasks(
            @Parameter(hidden = true) @AuthenticationPrincipal UserPrincipal principal,
            @Valid @ModelAttribute MyTaskQuery query) {
        return ApiResponse.success(tasks.listMyTasks(principal.getUserId(), query));
    }

    @Tag(name = "任务与履约")
    @GetMapping("/tasks/{taskId}")
    @Operation(summary = "读取任务详情")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", useReturnTypeSchema = true)
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404")
    public ApiResponse<TaskDetailView> getTaskDetail(
            @Parameter(hidden = true) @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable @Positive Long taskId) {
        Long currentUserId = principal == null ? null : principal.getUserId();
        return ApiResponse.success(tasks.getTaskDetail(taskId, currentUserId));
    }

    @Tag(name = "任务申请")
    @GetMapping("/tasks/{taskId}/applications")
    @Operation(summary = "查询任务接单申请")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", useReturnTypeSchema = true)
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404")
    public ApiResponse<List<TaskCandidateView>> listApplications(
            @Parameter(hidden = true) @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable @Positive Long taskId) {
        Long currentUserId = principal.getUserId();
        return ApiResponse.success(tasks.listApplications(currentUserId, taskId));
    }

    @Tag(name = "任务申请")
    @GetMapping("/task-applications/mine/page")
    @Operation(summary = "分页查询本人接单申请")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", useReturnTypeSchema = true)
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400")
    public ApiResponse<PagedResult<MyTaskApplicationView>> pageMyApplications(
            @Parameter(hidden = true) @AuthenticationPrincipal UserPrincipal principal,
            @Valid @ModelAttribute MyApplicationQuery query) {
        return ApiResponse.success(tasks.applicationPage(principal.getUserId(), query));
    }

    @Tag(name = "任务申请")
    @GetMapping("/task-applications/mine")
    @Operation(summary = "查询本人接单申请")
    public ApiResponse<List<MyTaskApplicationView>> listMyApplications(
            @Parameter(hidden = true) @AuthenticationPrincipal UserPrincipal principal) {
        Long currentUserId = principal.getUserId();
        return ApiResponse.success(tasks.listMyApplications(currentUserId));
    }

}
