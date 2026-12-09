package com.campusbridge.task.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import com.campusbridge.common.web.ApiResponse;
import com.campusbridge.task.dto.view.TaskApplicationView;
import com.campusbridge.task.service.TaskApplicationService;
import com.campusbridge.account.security.UserPrincipal;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;


@Tag(name = "任务申请")
@RestController
@RequestMapping("/task-applications")
@RequiredArgsConstructor
public class MyTaskApplicationController {
    private final TaskApplicationService taskApplicationService;

    @DeleteMapping("/{applicationId}")
    @Operation(summary = "撤回本人接单申请")
    public ApiResponse<TaskApplicationView> withdrawApplication(
            @Parameter(hidden = true) @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable @Positive Long applicationId) {
        Long currentUserId = principal.getUserId();
        return ApiResponse.success(TaskApplicationView.from(
                taskApplicationService.withdrawApplication(currentUserId, applicationId)));
    }
}
