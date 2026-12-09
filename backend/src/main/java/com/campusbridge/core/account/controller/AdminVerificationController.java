package com.campusbridge.core.account.controller;

import org.springframework.security.access.prepost.PreAuthorize;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import com.campusbridge.core.common.ApiResponse;
import com.campusbridge.core.common.PageQuery;
import com.campusbridge.core.common.PagedResult;
import com.campusbridge.core.account.dto.query.VerificationQuery;
import com.campusbridge.core.account.dto.request.ReasonRequest;
import com.campusbridge.core.account.dto.view.VerificationReviewView;
import com.campusbridge.core.account.dto.view.VerificationDetail;
import com.campusbridge.core.account.service.VerificationService;
import com.campusbridge.core.account.security.UserPrincipal;
import jakarta.validation.constraints.Positive;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "实名审核")
@RestController
@PreAuthorize("hasRole('ADMIN')")
@RequestMapping("/api/v1/admin")
@RequiredArgsConstructor
public class AdminVerificationController {
    private final VerificationService verificationService;

    @GetMapping("/verifications")
    @Operation(summary = "分页查询实名审核记录")
    public ApiResponse<PagedResult<VerificationDetail>> listVerifications(
            @Valid @ModelAttribute VerificationQuery query) {
        return ApiResponse.success(verificationService.list(
                query.getStatus(), query.getKeyword(), query.getPage(), query.getSize()));
    }

    @GetMapping("/verifications/pending")
    @Operation(summary = "分页查询待审核实名认证")
    public ApiResponse<PagedResult<VerificationDetail>> listPendingVerifications(
            @Valid @ModelAttribute PageQuery query) {
        return ApiResponse.success(verificationService.listPending(query.getPage(), query.getSize()));
    }

    @PostMapping("/verifications/{id}/approve")
    @Operation(summary = "通过实名认证")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", useReturnTypeSchema = true)
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "409")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "500")
    public ApiResponse<VerificationReviewView> approveVerification(
            @Parameter(hidden = true) @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable @Positive Long id) {
        Long adminUserId = principal.getUserId();
        VerificationReviewView result = verificationService.review(adminUserId, id, true, null);
        return ApiResponse.success(result);
    }

    @PostMapping("/verifications/{id}/reject")
    @Operation(summary = "驳回实名认证")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", useReturnTypeSchema = true)
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "409")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "500")
    public ApiResponse<VerificationReviewView> rejectVerification(
            @Parameter(hidden = true) @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable @Positive Long id,
            @Valid @RequestBody ReasonRequest body) {
        Long adminUserId = principal.getUserId();
        VerificationReviewView result = verificationService.review(adminUserId, id, false, body.reason());
        return ApiResponse.success(result);
    }
}
