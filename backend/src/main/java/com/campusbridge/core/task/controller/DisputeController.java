package com.campusbridge.core.task.controller;

import com.campusbridge.core.account.security.UserPrincipal;
import com.campusbridge.core.common.ApiResponse;
import com.campusbridge.core.common.PagedResult;
import com.campusbridge.core.task.dto.view.DisputeView;
import com.campusbridge.core.task.dto.view.TaskDisputeView;
import com.campusbridge.core.task.enums.DisputeRuling;
import com.campusbridge.core.task.enums.DisputeStatus;
import com.campusbridge.core.task.service.DisputeService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.Resource;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequiredArgsConstructor
public class DisputeController {
    private final DisputeService service;

    public record Open(@NotBlank @Size(max = 500) String reason) {
    }
    public record Evidence(@Size(max = 300) String note) {
    }
    public record Decision(@NotNull DisputeRuling ruling, @NotBlank @Size(max = 500) String note) {
    }

    @PostMapping(value = "/api/v1/tasks/{taskId}/disputes", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ApiResponse<TaskDisputeView> open(@AuthenticationPrincipal UserPrincipal user, @PathVariable long taskId,
                                         @Valid @RequestBody Open data) {
        return ApiResponse.success(TaskDisputeView.from(
                service.open(user.getUserId(), taskId, data.reason(), List.of())));
    }

    @PostMapping(value = "/api/v1/tasks/{taskId}/disputes", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ApiResponse<TaskDisputeView> openWithImages(@AuthenticationPrincipal UserPrincipal user,
            @PathVariable long taskId,
            @Valid @RequestPart Open data, @RequestPart(required = false) List<MultipartFile> files) {
        return ApiResponse.success(TaskDisputeView.from(service.open(user.getUserId(), taskId, data.reason(),
                files == null ? List.of() : files)));
    }

    @GetMapping("/api/v1/disputes/{id}")
    public ApiResponse<DisputeView> detail(@AuthenticationPrincipal UserPrincipal user, @PathVariable long id) {
        return ApiResponse.success(service.read(user.getUserId(), id));
    }

    @PostMapping(value = "/api/v1/disputes/{id}/evidence", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ApiResponse<Void> evidence(@AuthenticationPrincipal UserPrincipal user, @PathVariable long id,
                                      @Valid @RequestBody Evidence data) {
        service.supplement(user.getUserId(), id, data.note(), List.of());
        return ApiResponse.success();
    }

    @PostMapping(value = "/api/v1/disputes/{id}/evidence", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ApiResponse<Void> evidenceWithImages(@AuthenticationPrincipal UserPrincipal user, @PathVariable long id,
            @Valid @RequestPart Evidence data, @RequestPart(required = false) List<MultipartFile> files) {
        service.supplement(user.getUserId(), id, data.note(), files == null ? List.of() : files);
        return ApiResponse.success();
    }

    @GetMapping("/api/v1/disputes/{id}/images/{fileId}")
    public ResponseEntity<Resource> image(@AuthenticationPrincipal UserPrincipal user,
                                          @PathVariable long id, @PathVariable long fileId) {
        return service.image(user.getUserId(), id, fileId).toResponse();
    }

    @GetMapping("/api/v1/admin/disputes")
    public ApiResponse<PagedResult<TaskDisputeView>> list(@RequestParam(defaultValue = "OPEN") DisputeStatus status,
            @RequestParam(defaultValue = "1") int page, @RequestParam(defaultValue = "20") int size) {
        return ApiResponse.success(service.list(status, page, size).map(TaskDisputeView::from));
    }

    @PostMapping("/api/v1/admin/disputes/{id}/claim")
    public ApiResponse<TaskDisputeView> claim(@AuthenticationPrincipal UserPrincipal user, @PathVariable long id) {
        return ApiResponse.success(TaskDisputeView.from(service.claim(user.getUserId(), id)));
    }

    @PostMapping("/api/v1/admin/disputes/{id}/ruling")
    public ApiResponse<TaskDisputeView> resolve(@AuthenticationPrincipal UserPrincipal user,
                                           @PathVariable long id, @Valid @RequestBody Decision decision) {
        return ApiResponse.success(TaskDisputeView.from(
                service.resolve(user.getUserId(), id, decision.ruling(), decision.note())));
    }
}
