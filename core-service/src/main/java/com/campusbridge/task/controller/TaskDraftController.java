package com.campusbridge.task.controller;

import com.campusbridge.account.security.UserPrincipal;
import com.campusbridge.common.page.PagedResult;
import com.campusbridge.common.web.ApiResponse;
import com.campusbridge.task.dto.query.TaskRecordQuery;
import com.campusbridge.task.dto.request.CreateTaskRequest;
import com.campusbridge.task.dto.request.SaveTaskDraftRequest;
import com.campusbridge.task.dto.view.TaskDraftView;
import com.campusbridge.task.dto.view.TaskView;
import com.campusbridge.task.service.TaskDraftService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "任务与履约")
@io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "需要完成校园实名认证")
@RestController
@RequestMapping("/task-drafts")
@RequiredArgsConstructor
public class TaskDraftController {
    private final TaskDraftService drafts;

    @GetMapping
    @Operation(summary = "列出本人任务草稿")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", useReturnTypeSchema = true)
    public ApiResponse<List<TaskDraftView>> listTaskDrafts(
            @Parameter(hidden = true) @AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.success(drafts.list(principal.getUserId()));
    }

    @GetMapping("/page")
    @Operation(summary = "分页查询本人任务草稿")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", useReturnTypeSchema = true)
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400")
    public ApiResponse<PagedResult<TaskDraftView>> pageTaskDrafts(
            @Parameter(hidden = true) @AuthenticationPrincipal UserPrincipal principal,
            @Valid @ModelAttribute TaskRecordQuery query) {
        return ApiResponse.success(drafts.page(principal.getUserId(), query));
    }

    @GetMapping("/{draftId}")
    @Operation(summary = "读取本人任务草稿")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", useReturnTypeSchema = true)
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404")
    public ApiResponse<TaskDraftView> getTaskDraft(
            @Parameter(hidden = true) @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable @Positive long draftId) {
        return ApiResponse.success(drafts.get(principal.getUserId(), draftId));
    }

    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "保存新任务草稿")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "201", useReturnTypeSchema = true)
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400")
    public ApiResponse<TaskDraftView> createTaskDraft(
            @Parameter(hidden = true) @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody SaveTaskDraftRequest request) {
        return ApiResponse.success(drafts.create(principal.getUserId(), request));
    }

    @PutMapping(value = "/{draftId}", consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "更新本人任务草稿")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", useReturnTypeSchema = true)
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "409")
    public ApiResponse<TaskDraftView> updateTaskDraft(
            @Parameter(hidden = true) @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable @Positive long draftId,
            @RequestParam @Positive int draftVersion,
            @Valid @RequestBody SaveTaskDraftRequest request) {
        return ApiResponse.success(drafts.update(principal.getUserId(), draftId, draftVersion, request));
    }

    @DeleteMapping("/{draftId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "删除本人任务草稿")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "204")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "409")
    public void deleteTaskDraft(@Parameter(hidden = true) @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable @Positive long draftId, @RequestParam @Positive int draftVersion) {
        drafts.delete(principal.getUserId(), draftId, draftVersion);
    }

    @PostMapping(value = "/{draftId}/publish", consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "发布本人任务草稿")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", useReturnTypeSchema = true)
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "409")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "422")
    public ApiResponse<TaskView> publishTaskDraft(
            @Parameter(hidden = true) @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable @Positive long draftId,
            @RequestParam @Positive int draftVersion,
            @Valid @RequestBody CreateTaskRequest request) {
        return ApiResponse.success(drafts.publish(principal.getUserId(), draftId, draftVersion, request));
    }
}
