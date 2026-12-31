package com.campusbridge.task.controller;

import org.springframework.security.access.prepost.PreAuthorize;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import com.campusbridge.account.security.UserPrincipal;
import com.campusbridge.common.web.ApiResponse;
import com.campusbridge.common.page.PagedResult;
import com.campusbridge.task.dto.query.DisputeQuery;
import com.campusbridge.task.dto.request.DisputeEvidenceRequest;
import com.campusbridge.task.dto.request.OpenDisputeRequest;
import com.campusbridge.task.dto.request.ResolveDisputeRequest;
import com.campusbridge.task.dto.view.DisputeView;
import com.campusbridge.task.dto.view.TaskDisputeView;
import com.campusbridge.task.service.DisputeService;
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

@Tag(name = "履约争议")
@RestController
@RequiredArgsConstructor
public class DisputeController {
    private final DisputeService service;

    @PostMapping(value = "/tasks/{taskId}/disputes", consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "发起履约争议")
    public ApiResponse<TaskDisputeView> open(@Parameter(hidden = true) @AuthenticationPrincipal UserPrincipal user,
            @PathVariable @Positive long taskId,
            @Valid @RequestBody OpenDisputeRequest data) {
        return ApiResponse.success(TaskDisputeView.from(
                service.open(user.getUserId(), taskId, data.reason(), List.of())));
    }

    @PostMapping(value = "/tasks/{taskId}/disputes", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "附图片发起履约争议")
    public ApiResponse<TaskDisputeView> openWithImages(
            @Parameter(hidden = true) @AuthenticationPrincipal UserPrincipal user,
            @PathVariable @Positive long taskId,
            @Valid @RequestPart OpenDisputeRequest data,
            @RequestPart(value = "files", required = false) @Size(max = 9) List<MultipartFile> files) {
        return ApiResponse.success(TaskDisputeView.from(service.open(user.getUserId(), taskId, data.reason(),
                files == null ? List.of() : files)));
    }

    @GetMapping("/disputes/{id}")
    @Operation(summary = "读取履约争议详情")
    public ApiResponse<DisputeView> detail(@Parameter(hidden = true) @AuthenticationPrincipal UserPrincipal user,
            @PathVariable @Positive long id) {
        return ApiResponse.success(service.read(user.getUserId(), id));
    }

    @PostMapping(value = "/disputes/{id}/evidence", consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "提交文字举证")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", useReturnTypeSchema = true)
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "409")
    public ApiResponse<Void> evidence(@Parameter(hidden = true) @AuthenticationPrincipal UserPrincipal user,
            @PathVariable @Positive long id,
            @Valid @RequestBody DisputeEvidenceRequest data) {
        service.supplement(user.getUserId(), id, data.note(), List.of());
        return ApiResponse.success();
    }

    @PostMapping(value = "/disputes/{id}/evidence/images", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "提交图片举证")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", useReturnTypeSchema = true)
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "409")
    public ApiResponse<Void> evidenceWithImages(@Parameter(hidden = true) @AuthenticationPrincipal UserPrincipal user,
            @PathVariable @Positive long id,
            @RequestPart("files") @Size(min = 1, max = 9) List<MultipartFile> files,
            @RequestPart(value = "note", required = false) @Size(max = 300) String note) {
        service.supplement(user.getUserId(), id, note, files);
        return ApiResponse.success();
    }

    @GetMapping("/disputes/{id}/images/{fileId}")
    @Operation(summary = "读取争议举证图片")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", useReturnTypeSchema = true)
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404")
    public ResponseEntity<Resource> image(@Parameter(hidden = true) @AuthenticationPrincipal UserPrincipal user,
                                          @PathVariable @Positive long id, @PathVariable @Positive long fileId) {
        return service.image(user.getUserId(), id, fileId).toResponse();
    }

    @PreAuthorize("hasRole('ADMIN')")
    @GetMapping("/admin/disputes")
    @Operation(summary = "分页查询履约争议")
    public ApiResponse<PagedResult<TaskDisputeView>> list(@Valid @ModelAttribute DisputeQuery query) {
        return ApiResponse.success(service.list(query.getStatus(), query.getPage(), query.getSize())
                .map(TaskDisputeView::from));
    }

    @PreAuthorize("hasRole('ADMIN')")
    @PostMapping("/admin/disputes/{id}/claim")
    @Operation(summary = "认领待裁决争议")
    public ApiResponse<TaskDisputeView> claim(@Parameter(hidden = true) @AuthenticationPrincipal UserPrincipal user,
            @PathVariable @Positive long id) {
        return ApiResponse.success(TaskDisputeView.from(service.claim(user.getUserId(), id)));
    }

    @PreAuthorize("hasRole('ADMIN')")
    @PostMapping("/admin/disputes/{id}/ruling")
    @Operation(summary = "裁决履约争议")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", useReturnTypeSchema = true)
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "409")
    public ApiResponse<TaskDisputeView> resolve(@Parameter(hidden = true) @AuthenticationPrincipal UserPrincipal user,
            @PathVariable @Positive long id, @Valid @RequestBody ResolveDisputeRequest decision) {
        return ApiResponse.success(TaskDisputeView.from(
                service.resolve(user.getUserId(), id, decision.ruling(), decision.note(),
                        decision.latestEvidenceId())));
    }
}
