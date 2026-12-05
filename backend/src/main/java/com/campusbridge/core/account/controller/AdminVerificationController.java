package com.campusbridge.core.account.controller;

import com.campusbridge.core.common.ApiResponse;
import com.campusbridge.core.common.PagedResult;
import com.campusbridge.core.account.dto.request.ReasonRequest;
import com.campusbridge.core.account.dto.view.VerificationReviewView;
import com.campusbridge.core.account.dto.view.VerificationDetail;
import com.campusbridge.core.account.service.VerificationService;
import com.campusbridge.core.account.security.UserPrincipal;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin")
@RequiredArgsConstructor
public class AdminVerificationController {
    private final VerificationService verificationService;

    @GetMapping("/verifications/pending")
    public ApiResponse<PagedResult<VerificationDetail>> listPendingVerifications(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ApiResponse.success(verificationService.listPending(page, size));
    }

    @PostMapping("/verifications/{id}/approve")
    public ApiResponse<VerificationReviewView> approveVerification(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long id) {
        Long adminUserId = principal.getUserId();
        VerificationReviewView result = verificationService.review(adminUserId, id, true, null);
        return ApiResponse.success(result);
    }

    @PostMapping("/verifications/{id}/reject")
    public ApiResponse<VerificationReviewView> rejectVerification(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long id,
            @RequestBody ReasonRequest body) {
        Long adminUserId = principal.getUserId();
        String reason = body != null ? body.reason() : "";
        VerificationReviewView result = verificationService.review(adminUserId, id, false, reason);
        return ApiResponse.success(result);
    }
}
