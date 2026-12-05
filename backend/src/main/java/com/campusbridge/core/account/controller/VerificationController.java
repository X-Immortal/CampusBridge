package com.campusbridge.core.account.controller;

import com.campusbridge.core.common.ApiResponse;
import com.campusbridge.core.common.BusinessException;
import com.campusbridge.core.common.ErrorCode;
import com.campusbridge.core.account.dto.view.VerificationDetail;
import com.campusbridge.core.account.dto.request.CreateVerificationRequest;
import com.campusbridge.core.account.dto.view.VerificationCancelledView;
import com.campusbridge.core.account.dto.view.VerificationSubmissionView;
import com.campusbridge.core.account.service.VerificationService;
import com.campusbridge.core.account.security.UserPrincipal;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.http.HttpStatus;
import org.springframework.core.io.Resource;
import org.springframework.http.ResponseEntity;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/verifications")
@RequiredArgsConstructor
public class VerificationController {

    private final VerificationService verificationService;

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.ACCEPTED)
    public ApiResponse<VerificationSubmissionView> submitVerificationImage(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestPart("data") CreateVerificationRequest request,
            @RequestPart("file") MultipartFile file) {
        return ApiResponse.success(verificationService.submitImage(principal.getUserId(), request, file));
    }

    @GetMapping("/{verificationId}/image")
    public ResponseEntity<Resource> readImage(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable @Positive Long verificationId) {
        return verificationService.readImage(principal.getUserId(), principal.getRole(), verificationId).toResponse();
    }

    @DeleteMapping("/current")
    public ApiResponse<VerificationCancelledView> cancelCurrentVerification(
            @AuthenticationPrincipal UserPrincipal principal) {
        Long userId = principal.getUserId();
        return ApiResponse.success(verificationService.cancelLatestPending(userId));
    }

    @GetMapping
    public ApiResponse<VerificationDetail> getMyVerification(@AuthenticationPrincipal UserPrincipal principal) {
        Long userId = principal.getUserId();
        VerificationDetail verification = verificationService.getMyLatest(userId);
        if (verification == null) {
            throw new BusinessException(ErrorCode.VERIFICATION_NOT_FOUND);
        }
        return ApiResponse.success(verification);
    }
}
