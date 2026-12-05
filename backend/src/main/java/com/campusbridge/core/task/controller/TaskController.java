package com.campusbridge.core.task.controller;

import com.campusbridge.core.task.enums.TaskSort;
import com.campusbridge.core.common.ApiResponse;
import com.campusbridge.core.common.ErrorCode;
import com.campusbridge.core.common.BusinessException;
import com.campusbridge.core.task.service.GuestTaskMasker;
import com.campusbridge.core.task.dto.query.TaskQuery;
import com.campusbridge.core.task.dto.request.CompletionReasonRequest;
import com.campusbridge.core.task.dto.request.CreateTaskRequest;
import com.campusbridge.core.task.dto.request.ResendTaskRequest;
import com.campusbridge.core.task.dto.request.SaveTaskDraftRequest;
import com.campusbridge.core.task.dto.request.SubmitCompletionRequest;
import com.campusbridge.core.task.dto.request.TaskReasonRequest;
import com.campusbridge.core.task.dto.request.UpdateTaskRequest;
import com.campusbridge.core.task.dto.view.TaskDetailView;
import com.campusbridge.core.common.PagedResult;
import com.campusbridge.core.task.dto.view.TaskView;
import com.campusbridge.core.task.dto.view.CompletionProofView;
import com.campusbridge.core.task.dto.view.TaskFulfillmentView;
import com.campusbridge.core.task.enums.RewardType;
import com.campusbridge.core.task.enums.TaskCategory;
import com.campusbridge.core.task.enums.TaskStatus;
import com.campusbridge.core.task.service.CompletionService;
import com.campusbridge.core.task.service.TaskDetailService;
import com.campusbridge.core.task.service.TaskApplicationService;
import com.campusbridge.core.task.service.TaskService;
import com.campusbridge.core.account.security.UserPrincipal;
import jakarta.validation.Valid;
import org.springframework.core.io.Resource;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.multipart.MultipartFile;
import java.util.List;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/tasks")
@RequiredArgsConstructor
public class TaskController {
    private final TaskService taskService;
    private final TaskDetailService taskDetailService;
    private final CompletionService completionService;
    private final TaskApplicationService matching;

    @PostMapping("/{taskId}/accept")
    public ApiResponse<TaskFulfillmentView> acceptDirect(
            @AuthenticationPrincipal UserPrincipal principal, @PathVariable Long taskId) {
        return ApiResponse.success(TaskFulfillmentView.from(
                matching.acceptDirect(principal.getUserId(), taskId)));
    }

    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<TaskView> createTask(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody CreateTaskRequest request) {
        Long currentUserId = principal.getUserId();
        return ApiResponse.success(taskService.createTask(currentUserId, request));
    }

    @PostMapping(value = "/drafts", consumes = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<TaskView> saveDraft(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody SaveTaskDraftRequest request) {
        Long currentUserId = principal.getUserId();
        return ApiResponse.success(taskService.saveDraft(currentUserId, request));
    }

    @PostMapping(value = "/{taskId}/publish", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ApiResponse<TaskView> publishDraft(@AuthenticationPrincipal UserPrincipal principal,
                                              @PathVariable Long taskId,
                                              @Valid @RequestBody CreateTaskRequest request) {
        return ApiResponse.success(taskService.publishDraft(principal.getUserId(), taskId, request));
    }

    @PutMapping(value = "/{taskId}/draft", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ApiResponse<TaskView> updateDraft(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long taskId,
            @Valid @RequestBody SaveTaskDraftRequest request) {
        return ApiResponse.success(taskService.updateDraft(principal.getUserId(), taskId, request));
    }

    @GetMapping
    public ApiResponse<PagedResult<TaskView>> listTasks(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) TaskCategory category,
            @RequestParam(required = false) String campus,
            @RequestParam(required = false) TaskStatus status,
            @RequestParam(required = false) RewardType rewardType,
            @RequestParam(required = false) Boolean requiresProof,
            @RequestParam(required = false, defaultValue = "false") Boolean excludeExpired,
            @RequestParam(defaultValue = "false") boolean mine,
            @RequestParam(required = false, defaultValue = "CREATED_AT_DESC") TaskSort sortBy,
            @RequestParam(required = false, defaultValue = "1") Integer page,
            @RequestParam(required = false, defaultValue = "20") Integer size) {
        if (mine && principal == null) {
            throw new BusinessException(ErrorCode.AUTHENTICATION_REQUIRED);
        }
        TaskQuery query = TaskQuery.builder()
                .workspaceUserId(mine ? principal.getUserId() : null)
                .keyword(keyword)
                .category(category)
                .campus(campus)
                .status(status)
                .rewardType(rewardType)
                .requiresProof(requiresProof)
                .excludeExpired(excludeExpired)
                .sortBy(sortBy)
                .page(page)
                .size(size)
                .build();
        PagedResult<TaskView> result = taskService.listTasks(query);
        Long currentUserId = principal == null ? null : principal.getUserId();
        result.getItems().forEach(task -> GuestTaskMasker.maskForGuest(task, currentUserId));
        return ApiResponse.success(result);
    }

    @GetMapping("/{taskId}")
    public ApiResponse<TaskDetailView> getTaskDetail(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long taskId,
            @RequestParam(required = false) Long fulfillmentId) {
        Long currentUserId = principal == null ? null : principal.getUserId();
        var detail = taskDetailService.getTaskDetail(taskId, currentUserId, fulfillmentId);
        detail.setTask(GuestTaskMasker.maskForGuest(detail.getTask(), currentUserId));
        return ApiResponse.success(detail);
    }

    @PutMapping(value = "/{taskId}", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ApiResponse<TaskView> updateTask(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long taskId,
            @Valid @RequestBody UpdateTaskRequest request) {
        Long currentUserId = principal.getUserId();
        return ApiResponse.success(taskService.updateTask(currentUserId, taskId, request));
    }

    @DeleteMapping("/{taskId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void cancelTask(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long taskId,
            @Size(max = 300, message = "reason is too long") @RequestParam(required = false) String reason) {
        Long currentUserId = principal.getUserId();
        taskService.cancelTask(currentUserId, taskId, reason);
    }

    @PostMapping("/{taskId}/provider-withdrawal")
    public ApiResponse<TaskView> withdrawProvider(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long taskId,
            @Valid @RequestBody TaskReasonRequest request) {
        Long currentUserId = principal.getUserId();
        return ApiResponse.success(
                completionService.withdrawFromTask(currentUserId, taskId, request.reason()));
    }

    @DeleteMapping("/{taskId}/draft")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteDraft(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long taskId) {
        Long currentUserId = principal.getUserId();
        taskService.deleteDraft(currentUserId, taskId);
    }

    @PostMapping(value = "/{taskId}/resend", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ApiResponse<TaskView> resendTask(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long taskId,
            @Valid @RequestBody(required = false) ResendTaskRequest request) {
        Long currentUserId = principal.getUserId();
        return ApiResponse.success(taskService.resendTask(currentUserId, taskId, request));
    }

    @PostMapping(value = "/{taskId}/completion", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ApiResponse<CompletionProofView> submitCompletion(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long taskId,
            @Valid @RequestBody SubmitCompletionRequest request) {
        Long currentUserId = principal.getUserId();
        return ApiResponse.success(CompletionProofView.from(
                completionService.submitCompletionProof(currentUserId, taskId, request)));
    }

    @PostMapping(value = "/{taskId}/completion", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ApiResponse<CompletionProofView> submitCompletionWithImages(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long taskId,
            @Valid @RequestPart("data") SubmitCompletionRequest request,
            @RequestPart(value = "files", required = false) List<MultipartFile> files) {
        return ApiResponse.success(CompletionProofView.from(completionService.submitCompletionProof(
                principal.getUserId(), taskId, request, files == null ? List.of() : files)));
    }

    @GetMapping("/{taskId}/completion/{proofId}/images/{fileId}")
    public ResponseEntity<Resource> readCompletionImage(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long taskId,
            @PathVariable Long proofId,
            @PathVariable Long fileId) {
        return completionService.readImage(principal.getUserId(), taskId, proofId, fileId).toResponse();
    }

    @PostMapping("/{taskId}/completion/confirm")
    public ApiResponse<Void> confirmCompletion(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long taskId) {
        Long currentUserId = principal.getUserId();
        completionService.confirmCompletion(currentUserId, taskId);
        return ApiResponse.success();
    }

    @PostMapping("/{taskId}/completion/reject")
    public ApiResponse<Void> rejectCompletion(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long taskId,
            @Valid @RequestBody CompletionReasonRequest request) {
        Long currentUserId = principal.getUserId();
        String reason = request.reason();
        completionService.rejectCompletion(currentUserId, taskId, reason);
        return ApiResponse.success();
    }

}
