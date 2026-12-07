package com.campusbridge.core.task.controller;

import com.campusbridge.core.account.security.UserPrincipal;
import com.campusbridge.core.common.ApiResponse;
import com.campusbridge.core.task.dto.request.CreateTaskRequest;
import com.campusbridge.core.task.dto.request.SaveTaskDraftRequest;
import com.campusbridge.core.task.dto.view.TaskDraftView;
import com.campusbridge.core.task.dto.view.TaskView;
import com.campusbridge.core.task.service.TaskDraftService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/task-drafts")
@RequiredArgsConstructor
public class TaskDraftController {
    private final TaskDraftService drafts;

    @GetMapping
    @Operation(summary = "列出本人任务草稿")
    public ApiResponse<List<TaskDraftView>> list(
            @Parameter(hidden = true) @AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.success(drafts.list(principal.getUserId()));
    }

    @GetMapping("/{draftId}")
    @Operation(summary = "读取本人任务草稿")
    public ApiResponse<TaskDraftView> get(
            @Parameter(hidden = true) @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable @Positive long draftId) {
        return ApiResponse.success(drafts.get(principal.getUserId(), draftId));
    }

    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "保存新任务草稿")
    public ApiResponse<TaskDraftView> create(
            @Parameter(hidden = true) @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody SaveTaskDraftRequest request) {
        return ApiResponse.success(drafts.create(principal.getUserId(), request));
    }

    @PutMapping(value = "/{draftId}", consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "更新本人任务草稿")
    public ApiResponse<TaskDraftView> update(
            @Parameter(hidden = true) @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable @Positive long draftId,
            @Valid @RequestBody SaveTaskDraftRequest request) {
        return ApiResponse.success(drafts.update(principal.getUserId(), draftId, request));
    }

    @DeleteMapping("/{draftId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "删除本人任务草稿")
    public void delete(@Parameter(hidden = true) @AuthenticationPrincipal UserPrincipal principal,
                       @PathVariable @Positive long draftId) {
        drafts.delete(principal.getUserId(), draftId);
    }

    @PostMapping(value = "/{draftId}/publish", consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "发布本人任务草稿")
    public ApiResponse<TaskView> publish(
            @Parameter(hidden = true) @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable @Positive long draftId,
            @Valid @RequestBody CreateTaskRequest request) {
        return ApiResponse.success(drafts.publish(principal.getUserId(), draftId, request));
    }
}
