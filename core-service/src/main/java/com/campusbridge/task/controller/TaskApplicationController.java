package com.campusbridge.task.controller;

import com.campusbridge.account.security.UserPrincipal;
import com.campusbridge.common.web.ApiResponse;
import com.campusbridge.task.dto.request.CreateTaskApplicationRequest;
import com.campusbridge.task.dto.request.TaskVersionRequest;
import com.campusbridge.task.dto.view.TaskApplicationView;
import com.campusbridge.task.service.TaskApplicationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "任务申请")
@RestController
@RequestMapping("/tasks/{taskId}/applications")
@RequiredArgsConstructor
public class TaskApplicationController {
    private final TaskApplicationService taskApplicationService;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "提交接单申请")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "201", useReturnTypeSchema = true)
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "409")
    public ApiResponse<TaskApplicationView> createApplication(
            @Parameter(hidden = true) @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable @Positive Long taskId,
            @Valid @RequestBody CreateTaskApplicationRequest request) {
        Long currentUserId = principal.getUserId();
        return ApiResponse.success(TaskApplicationView.from(
                taskApplicationService.createApplication(currentUserId, taskId, request)));
    }

    @PostMapping("/{applicationId}/accept")
    @Operation(summary = "选定任务接单者")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", useReturnTypeSchema = true)
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "409")
    public ApiResponse<TaskApplicationView> acceptApplication(
            @Parameter(hidden = true) @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable @Positive Long taskId,
            @PathVariable @Positive Long applicationId, @Valid @RequestBody TaskVersionRequest form) {
        Long currentUserId = principal.getUserId();
        return ApiResponse.success(TaskApplicationView.from(
                taskApplicationService.acceptApplication(currentUserId, taskId, applicationId, form.termsVersion())));
    }
}
