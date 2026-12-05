package com.campusbridge.core.task.controller;

import com.campusbridge.core.common.ApiResponse;
import com.campusbridge.core.task.dto.view.MyTaskApplicationView;
import com.campusbridge.core.task.dto.view.TaskApplicationView;
import com.campusbridge.core.task.service.TaskApplicationService;
import com.campusbridge.core.account.security.UserPrincipal;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/task-applications")
@RequiredArgsConstructor
public class MyTaskApplicationController {
    private final TaskApplicationService taskApplicationService;

    @GetMapping("/mine")
    public ApiResponse<List<MyTaskApplicationView>> listMyApplications(
            @AuthenticationPrincipal UserPrincipal principal) {
        Long currentUserId = principal.getUserId();
        return ApiResponse.success(taskApplicationService.listMyApplications(currentUserId));
    }

    @DeleteMapping("/{applicationId}")
    public ApiResponse<TaskApplicationView> withdrawApplication(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable @Positive Long applicationId) {
        Long currentUserId = principal.getUserId();
        return ApiResponse.success(TaskApplicationView.from(
                taskApplicationService.withdrawApplication(currentUserId, applicationId)));
    }
}
