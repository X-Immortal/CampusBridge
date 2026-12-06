package com.campusbridge.core.task.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import com.campusbridge.core.common.ApiResponse;
import com.campusbridge.core.task.dto.request.CancelTaskRequest;
import com.campusbridge.core.task.dto.request.CompletionReasonRequest;
import com.campusbridge.core.task.dto.request.CreateTaskRequest;
import com.campusbridge.core.task.dto.request.ResendTaskRequest;
import com.campusbridge.core.task.dto.request.SaveTaskDraftRequest;
import com.campusbridge.core.task.dto.request.SubmitCompletionRequest;
import com.campusbridge.core.task.dto.request.TaskReasonRequest;
import com.campusbridge.core.task.dto.request.UpdateTaskRequest;
import com.campusbridge.core.task.dto.view.TaskWriteView;
import com.campusbridge.core.task.dto.view.CompletionProofView;
import com.campusbridge.core.task.dto.view.TaskFulfillmentView;
import com.campusbridge.core.task.service.CompletionService;
import com.campusbridge.core.task.service.TaskApplicationService;
import com.campusbridge.core.task.service.TaskService;
import com.campusbridge.core.account.security.UserPrincipal;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import org.springframework.core.io.Resource;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.multipart.MultipartFile;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "任务与履约")
@RestController
@RequiredArgsConstructor
public class TaskController {
    private final TaskService taskService;
    private final CompletionService completionService;
    private final TaskApplicationService matching;

    @PostMapping("/api/v1/tasks/{taskId}/accept")
    @Operation(summary = "直接接单")
    public ApiResponse<TaskFulfillmentView> acceptDirect(
            @Parameter(hidden = true) @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable @Positive Long taskId) {
        return ApiResponse.success(TaskFulfillmentView.from(
                matching.acceptDirect(principal.getUserId(), taskId)));
    }

    @PostMapping(value = "/api/v1/tasks", consumes = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "发布任务")
    public ApiResponse<TaskWriteView> createTask(
            @Parameter(hidden = true) @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody CreateTaskRequest request) {
        Long currentUserId = principal.getUserId();
        return ApiResponse.success(new TaskWriteView(taskService.createTask(currentUserId, request)));
    }

    @PostMapping(value = "/api/v1/tasks/drafts", consumes = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "保存新任务草稿")
    public ApiResponse<TaskWriteView> saveDraft(
            @Parameter(hidden = true) @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody SaveTaskDraftRequest request) {
        Long currentUserId = principal.getUserId();
        return ApiResponse.success(new TaskWriteView(taskService.saveDraft(currentUserId, request)));
    }

    @PostMapping(value = "/api/v1/tasks/{taskId}/publish", consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "正式发布任务草稿")
    public ApiResponse<TaskWriteView> publishDraft(
            @Parameter(hidden = true) @AuthenticationPrincipal UserPrincipal principal,
                                              @PathVariable @Positive Long taskId,
                                              @Valid @RequestBody CreateTaskRequest request) {
        var task = taskService.publishDraft(principal.getUserId(), taskId, request);
        return ApiResponse.success(new TaskWriteView(task));
    }

    @PutMapping(value = "/api/v1/tasks/{taskId}/draft", consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "修改任务草稿")
    public ApiResponse<TaskWriteView> updateDraft(
            @Parameter(hidden = true) @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable @Positive Long taskId,
            @Valid @RequestBody SaveTaskDraftRequest request) {
        var task = taskService.updateDraft(principal.getUserId(), taskId, request);
        return ApiResponse.success(new TaskWriteView(task));
    }

    @PutMapping(value = "/api/v1/tasks/{taskId}", consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "编辑招募中或审核驳回的任务")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", useReturnTypeSchema = true)
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "409")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "422")
    public ApiResponse<TaskWriteView> updateTask(
            @Parameter(hidden = true) @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable @Positive Long taskId,
            @Valid @RequestBody UpdateTaskRequest request) {
        Long currentUserId = principal.getUserId();
        return ApiResponse.success(new TaskWriteView(taskService.updateTask(currentUserId, taskId, request)));
    }

    @PostMapping("/api/v1/tasks/{taskId}/cancel")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "取消待审或招募中的任务")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "409")
    public void cancelTask(
            @Parameter(hidden = true) @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable @Positive Long taskId,
            @Valid @RequestBody(required = false) CancelTaskRequest request) {
        Long currentUserId = principal.getUserId();
        taskService.cancelTask(currentUserId, taskId, request == null ? null : request.reason());
    }

    @PostMapping("/api/v1/tasks/{taskId}/provider-withdrawal")
    @Operation(summary = "接单者退出履约")
    public ApiResponse<TaskWriteView> withdrawProvider(
            @Parameter(hidden = true) @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable @Positive Long taskId,
            @Valid @RequestBody TaskReasonRequest request) {
        Long currentUserId = principal.getUserId();
        var task = completionService.withdrawFromTask(currentUserId, taskId, request.reason());
        return ApiResponse.success(new TaskWriteView(task));
    }

    @DeleteMapping("/api/v1/tasks/{taskId}/draft")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "删除任务草稿")
    public void deleteDraft(
            @Parameter(hidden = true) @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable @Positive Long taskId) {
        Long currentUserId = principal.getUserId();
        taskService.deleteDraft(currentUserId, taskId);
    }

    @PostMapping(value = "/api/v1/tasks/{taskId}/resend", consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "复制任务并重新发布")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", useReturnTypeSchema = true)
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "409")
    public ApiResponse<TaskWriteView> resendTask(
            @Parameter(hidden = true) @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable @Positive Long taskId,
            @Valid @RequestBody ResendTaskRequest request) {
        Long currentUserId = principal.getUserId();
        return ApiResponse.success(new TaskWriteView(taskService.resendTask(currentUserId, taskId, request)));
    }

    @PostMapping(value = "/api/v1/tasks/{taskId}/completion", consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "提交文字完成凭证")
    public ApiResponse<CompletionProofView> submitCompletion(
            @Parameter(hidden = true) @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable @Positive Long taskId,
            @Valid @RequestBody SubmitCompletionRequest request) {
        Long currentUserId = principal.getUserId();
        return ApiResponse.success(CompletionProofView.from(
                completionService.submitCompletionProof(currentUserId, taskId, request)));
    }

    @PostMapping(value = "/api/v1/tasks/{taskId}/completion", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "提交图文完成凭证")
    public ApiResponse<CompletionProofView> submitCompletionWithImages(
            @Parameter(hidden = true) @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable @Positive Long taskId,
            @Valid @RequestPart("data") SubmitCompletionRequest request,
            @RequestPart(value = "files", required = false) List<MultipartFile> files) {
        return ApiResponse.success(CompletionProofView.from(completionService.submitCompletionProof(
                principal.getUserId(), taskId, request, files == null ? List.of() : files)));
    }

    @GetMapping("/api/v1/tasks/{taskId}/completion/{proofId}/images/{fileId}")
    @Operation(summary = "读取完成凭证图片")
    public ResponseEntity<Resource> readCompletionImage(
            @Parameter(hidden = true) @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable @Positive Long taskId,
            @PathVariable @Positive Long proofId,
            @PathVariable @Positive Long fileId) {
        return completionService.readImage(principal.getUserId(), taskId, proofId, fileId).toResponse();
    }

    @PostMapping("/api/v1/tasks/{taskId}/completion/confirm")
    @Operation(summary = "确认履约完成")
    public ApiResponse<Void> confirmCompletion(
            @Parameter(hidden = true) @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable @Positive Long taskId) {
        Long currentUserId = principal.getUserId();
        completionService.confirmCompletion(currentUserId, taskId);
        return ApiResponse.success();
    }

    @PostMapping("/api/v1/tasks/{taskId}/completion/reject")
    @Operation(summary = "退回完成凭证")
    public ApiResponse<Void> rejectCompletion(
            @Parameter(hidden = true) @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable @Positive Long taskId,
            @Valid @RequestBody CompletionReasonRequest request) {
        Long currentUserId = principal.getUserId();
        String reason = request.reason();
        completionService.rejectCompletion(currentUserId, taskId, reason);
        return ApiResponse.success();
    }

}
