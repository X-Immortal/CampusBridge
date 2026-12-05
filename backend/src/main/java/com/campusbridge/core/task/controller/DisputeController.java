package com.campusbridge.core.task.controller;

import com.campusbridge.core.account.security.UserPrincipal;
import com.campusbridge.core.common.ApiResponse;
import com.campusbridge.core.common.PagedResult;
import com.campusbridge.core.task.dto.query.DisputeQuery;
import com.campusbridge.core.task.dto.request.DisputeEvidenceRequest;
import com.campusbridge.core.task.dto.request.OpenDisputeRequest;
import com.campusbridge.core.task.dto.request.ResolveDisputeRequest;
import com.campusbridge.core.task.dto.view.DisputeView;
import com.campusbridge.core.task.dto.view.TaskDisputeView;
import com.campusbridge.core.task.service.DisputeService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import java.util.List;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.Resource;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequiredArgsConstructor
public class DisputeController {
    private final DisputeService service;

    @PostMapping(value = "/api/v1/tasks/{taskId}/disputes", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ApiResponse<TaskDisputeView> open(@AuthenticationPrincipal UserPrincipal user,
            @PathVariable @Positive long taskId,
            @Valid @RequestBody OpenDisputeRequest data) {
        return ApiResponse.success(TaskDisputeView.from(
                service.open(user.getUserId(), taskId, data.reason(), List.of())));
    }

    @PostMapping(value = "/api/v1/tasks/{taskId}/disputes", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ApiResponse<TaskDisputeView> openWithImages(@AuthenticationPrincipal UserPrincipal user,
            @PathVariable @Positive long taskId,
            @Valid @RequestPart OpenDisputeRequest data, @RequestPart(required = false) List<MultipartFile> files) {
        return ApiResponse.success(TaskDisputeView.from(service.open(user.getUserId(), taskId, data.reason(),
                files == null ? List.of() : files)));
    }

    @GetMapping("/api/v1/disputes/{id}")
    public ApiResponse<DisputeView> detail(@AuthenticationPrincipal UserPrincipal user,
            @PathVariable @Positive long id) {
        return ApiResponse.success(service.read(user.getUserId(), id));
    }

    @PostMapping(value = "/api/v1/disputes/{id}/evidence", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ApiResponse<Void> evidence(@AuthenticationPrincipal UserPrincipal user,
            @PathVariable @Positive long id,
            @Valid @RequestBody DisputeEvidenceRequest data) {
        service.supplement(user.getUserId(), id, data.note(), List.of());
        return ApiResponse.success();
    }

    @PostMapping(value = "/api/v1/disputes/{id}/evidence/images", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ApiResponse<Void> evidenceWithImages(@AuthenticationPrincipal UserPrincipal user,
            @PathVariable @Positive long id,
            @RequestPart @Size(min = 1, max = 9) List<MultipartFile> files,
            @RequestPart(required = false) @Size(max = 300) String note) {
        service.supplement(user.getUserId(), id, note, files);
        return ApiResponse.success();
    }

    @GetMapping("/api/v1/disputes/{id}/images/{fileId}")
    public ResponseEntity<Resource> image(@AuthenticationPrincipal UserPrincipal user,
                                          @PathVariable @Positive long id, @PathVariable @Positive long fileId) {
        return service.image(user.getUserId(), id, fileId).toResponse();
    }

    @GetMapping("/api/v1/admin/disputes")
    public ApiResponse<PagedResult<TaskDisputeView>> list(@Valid @ModelAttribute DisputeQuery query) {
        return ApiResponse.success(service.list(query.getStatus(), query.getPage(), query.getSize())
                .map(TaskDisputeView::from));
    }

    @PostMapping("/api/v1/admin/disputes/{id}/claim")
    public ApiResponse<TaskDisputeView> claim(@AuthenticationPrincipal UserPrincipal user,
            @PathVariable @Positive long id) {
        return ApiResponse.success(TaskDisputeView.from(service.claim(user.getUserId(), id)));
    }

    @PostMapping("/api/v1/admin/disputes/{id}/ruling")
    public ApiResponse<TaskDisputeView> resolve(@AuthenticationPrincipal UserPrincipal user,
            @PathVariable @Positive long id, @Valid @RequestBody ResolveDisputeRequest decision) {
        return ApiResponse.success(TaskDisputeView.from(
                service.resolve(user.getUserId(), id, decision.ruling(), decision.note())));
    }
}
