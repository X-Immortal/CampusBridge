package com.campusbridge.core.task.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import com.campusbridge.core.common.ApiResponse;
import com.campusbridge.core.task.dto.request.CreateTaskApplicationRequest;
import com.campusbridge.core.task.dto.view.TaskApplicationCandidateView;
import com.campusbridge.core.task.dto.view.TaskApplicationView;
import com.campusbridge.core.task.service.TaskApplicationService;
import com.campusbridge.core.account.security.UserPrincipal;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Tag(name = "任务申请")
@RestController
@RequestMapping("/api/v1/tasks/{taskId}/applications")
@RequiredArgsConstructor
public class TaskApplicationController {
    private final TaskApplicationService taskApplicationService;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "提交接单申请")
    public ApiResponse<TaskApplicationView> createApplication(
            @Parameter(hidden = true) @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable @Positive Long taskId,
            @Valid @RequestBody CreateTaskApplicationRequest request) {
        Long currentUserId = principal.getUserId();
        return ApiResponse.success(TaskApplicationView.from(
                taskApplicationService.createApplication(currentUserId, taskId, request)));
    }

    @GetMapping
    @Operation(summary = "查询任务接单申请")
    public ApiResponse<List<TaskApplicationCandidateView>> listApplications(
            @Parameter(hidden = true) @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable @Positive Long taskId) {
        Long currentUserId = principal.getUserId();
        return ApiResponse.success(taskApplicationService.listApplications(currentUserId, taskId));
    }

    @PostMapping("/{applicationId}/accept")
    @Operation(summary = "选定任务接单者")
    public ApiResponse<TaskApplicationView> acceptApplication(
            @Parameter(hidden = true) @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable @Positive Long taskId,
            @PathVariable @Positive Long applicationId) {
        Long currentUserId = principal.getUserId();
        return ApiResponse.success(TaskApplicationView.from(
                taskApplicationService.acceptApplication(currentUserId, taskId, applicationId)));
    }
}
