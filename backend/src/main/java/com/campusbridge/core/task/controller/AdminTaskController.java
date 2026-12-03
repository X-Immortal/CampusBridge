package com.campusbridge.core.task.controller;

import com.campusbridge.core.common.ApiResponse;
import com.campusbridge.core.common.PagedResult;
import com.campusbridge.core.task.dto.request.TaskReasonRequest;
import com.campusbridge.core.task.dto.view.TaskView;
import com.campusbridge.core.task.entity.Task;
import com.campusbridge.core.task.service.TaskModerationService;
import com.campusbridge.core.account.security.UserPrincipal;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/admin")
@RequiredArgsConstructor
public class AdminTaskController {
    private final TaskModerationService taskModerationService;

    @GetMapping("/moderation/tasks/pending")
    public ApiResponse<List<TaskView>> listPendingTasks(
            @RequestParam(required = false, defaultValue = "1") Integer page,
            @RequestParam(required = false, defaultValue = "20") Integer size) {
        return ApiResponse.success(taskModerationService.listPendingTasks(page, size));
    }

    @PostMapping("/moderation/tasks/{taskId}/approve")
    public ApiResponse<Task> approveTask(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long taskId) {

        Long adminUserId = principal.getUserId();
        return ApiResponse.success(taskModerationService.approveTask(adminUserId, taskId));
    }

    @PostMapping("/moderation/tasks/{taskId}/reject")
    public ApiResponse<Task> rejectTask(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long taskId,
            @Valid @RequestBody(required = false) TaskReasonRequest request) {

        Long adminUserId = principal.getUserId();
        String reason = request == null ? null : request.reason();
        return ApiResponse.success(taskModerationService.rejectTask(adminUserId, taskId, reason));
    }

    @GetMapping("/appeals")
    public ApiResponse<PagedResult<TaskView>> listAppeals(
            @RequestParam(required = false, defaultValue = "1") Integer page,
            @RequestParam(required = false, defaultValue = "20") Integer size) {
        return ApiResponse.success(taskModerationService.listAppeals(page, size));
    }

    @PostMapping("/appeals/{taskId}/dismiss")
    public ApiResponse<Void> dismissAppeal(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long taskId) {

        Long adminUserId = principal.getUserId();
        taskModerationService.dismissAppeal(adminUserId, taskId);
        return ApiResponse.success();
    }

    @PostMapping("/appeals/{taskId}/punish")
    public ApiResponse<Void> punishAppeal(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long taskId) {

        Long adminUserId = principal.getUserId();
        taskModerationService.punishAppeal(adminUserId, taskId);
        return ApiResponse.success();
    }
}
