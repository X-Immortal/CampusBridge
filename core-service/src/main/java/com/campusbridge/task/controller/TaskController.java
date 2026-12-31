package com.campusbridge.task.controller;

import com.campusbridge.account.security.UserPrincipal;
import com.campusbridge.common.web.ApiResponse;
import com.campusbridge.task.dto.request.CompletionReasonRequest;
import com.campusbridge.task.dto.request.ConfirmCompletionRequest;
import com.campusbridge.task.dto.request.CreateTaskRequest;
import com.campusbridge.task.dto.request.EditTaskRequest;
import com.campusbridge.task.dto.request.ExtendTaskRequest;
import com.campusbridge.task.dto.request.SubmitCompletionRequest;
import com.campusbridge.task.dto.request.TaskVersionRequest;
import com.campusbridge.task.dto.view.CompletionProofView;
import com.campusbridge.task.dto.view.TaskView;
import com.campusbridge.task.service.CompletionService;
import com.campusbridge.task.service.TaskApplicationService;
import com.campusbridge.task.service.TaskService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@Tag(name = "任务与履约")
@RestController
@RequiredArgsConstructor
public class TaskController {
    private final TaskService taskService;
    private final CompletionService completionService;
    private final TaskApplicationService matching;

    @PostMapping("/tasks/{taskId}/accept")
    @Operation(summary = "直接接单")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", useReturnTypeSchema = true)
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "409")
    public ApiResponse<TaskView> acceptDirect(
            @Parameter(hidden = true) @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable @Positive Long taskId, @Valid @RequestBody TaskVersionRequest request) {
        return ApiResponse.success(matching.acceptDirect(principal.getUserId(), taskId, request.termsVersion()));
    }

    @PutMapping("/tasks/{taskId}")
    @Operation(summary = "修改招募中的任务约定")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", useReturnTypeSchema = true)
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "409")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "422")
    public ApiResponse<TaskView> editTask(@AuthenticationPrincipal UserPrincipal principal,
            @PathVariable @Positive long taskId, @Valid @RequestBody EditTaskRequest request) {
        return ApiResponse.success(taskService.edit(principal.getUserId(), taskId, request));
    }

    @PostMapping("/tasks/{taskId}/extend")
    @Operation(summary = "延长交付期限")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", useReturnTypeSchema = true)
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "409")
    public ApiResponse<TaskView> extendTask(@AuthenticationPrincipal UserPrincipal principal,
            @PathVariable @Positive long taskId, @Valid @RequestBody ExtendTaskRequest request) {
        return ApiResponse.success(taskService.extend(principal.getUserId(), taskId, request.deliveryDeadline()));
    }

    @PostMapping(value = "/tasks", consumes = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "发布任务")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "201", useReturnTypeSchema = true)
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "需要完成校园实名认证")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "409")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "422")
    public ApiResponse<TaskView> createTask(
            @Parameter(hidden = true) @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody CreateTaskRequest request) {
        Long currentUserId = principal.getUserId();
        return ApiResponse.success(taskService.createTask(currentUserId, request));
    }

    @PostMapping("/tasks/{taskId}/cancel")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "取消待审或招募中的任务")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "409")
    public void cancelTask(
            @Parameter(hidden = true) @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable @Positive Long taskId) {
        taskService.cancelTask(principal.getUserId(), taskId);
    }

    @PostMapping(value = "/tasks/{taskId}/completion", consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "提交文字完成凭证")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", useReturnTypeSchema = true)
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "409")
    public ApiResponse<CompletionProofView> submitCompletion(
            @Parameter(hidden = true) @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable @Positive Long taskId,
            @Valid @RequestBody SubmitCompletionRequest request) {
        Long currentUserId = principal.getUserId();
        return ApiResponse.success(CompletionProofView.from(
                completionService.submitCompletionProof(currentUserId, taskId, request)));
    }

    @PostMapping(value = "/tasks/{taskId}/completion", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "提交图文完成凭证")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", useReturnTypeSchema = true)
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "409")
    public ApiResponse<CompletionProofView> submitCompletionWithImages(
            @Parameter(hidden = true) @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable @Positive Long taskId,
            @Valid @RequestPart("data") SubmitCompletionRequest request,
            @RequestPart(value = "files", required = false) @Size(max = 9) List<MultipartFile> files) {
        return ApiResponse.success(CompletionProofView.from(completionService.submitCompletionProof(
                principal.getUserId(), taskId, request, files == null ? List.of() : files)));
    }

    @GetMapping("/tasks/{taskId}/completion/{proofId}/images/{fileId}")
    @Operation(summary = "读取完成凭证图片")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", useReturnTypeSchema = true)
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404")
    public ResponseEntity<Resource> readCompletionImage(
            @Parameter(hidden = true) @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable @Positive Long taskId,
            @PathVariable @Positive Long proofId,
            @PathVariable @Positive Long fileId) {
        return completionService.readImage(principal.getUserId(), taskId, proofId, fileId).toResponse();
    }

    @PostMapping("/tasks/{taskId}/completion/confirm")
    @Operation(summary = "确认履约完成")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", useReturnTypeSchema = true)
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "409")
    public ApiResponse<Void> confirmCompletion(
            @Parameter(hidden = true) @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable @Positive Long taskId,
            @Valid @RequestBody ConfirmCompletionRequest request) {
        completionService.confirmCompletion(principal.getUserId(), taskId, request.proofId());
        return ApiResponse.success();
    }

    @PostMapping("/tasks/{taskId}/completion/reject")
    @Operation(summary = "退回完成凭证")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", useReturnTypeSchema = true)
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "409")
    public ApiResponse<Void> rejectCompletion(
            @Parameter(hidden = true) @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable @Positive Long taskId,
            @Valid @RequestBody CompletionReasonRequest request) {
        completionService.rejectCompletion(principal.getUserId(), taskId, request.proofId(),
                request.reason());
        return ApiResponse.success();
    }

}
