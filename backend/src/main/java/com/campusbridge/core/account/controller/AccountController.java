package com.campusbridge.core.account.controller;

import com.campusbridge.core.account.channel.CodePurpose;
import com.campusbridge.core.account.dto.request.ChangePasswordRequest;
import com.campusbridge.core.account.dto.request.EmailCodeRequest;
import com.campusbridge.core.account.dto.request.EmailRequest;
import com.campusbridge.core.account.security.UserPrincipal;
import com.campusbridge.core.account.service.AuthService;
import com.campusbridge.core.common.ApiResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/account")
@RequiredArgsConstructor
public class AccountController {
    private final AuthService auth;

    @PutMapping("/password")
    public ApiResponse<Void> changePassword(@AuthenticationPrincipal UserPrincipal principal,
                                           @Valid @RequestBody ChangePasswordRequest body) {
        auth.changePassword(principal.getUserId(), principal.getSid(), body.oldPassword(), body.newPassword());
        return ApiResponse.success();
    }

    @PutMapping("/email")
    public ApiResponse<Void> sendEmailChangeCode(@AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody EmailRequest body, HttpServletRequest request) {
        auth.sendCode(CodePurpose.CHANGE_EMAIL, principal.getUserId(), body.email(), request.getRemoteAddr());
        return ApiResponse.success();
    }

    @PutMapping("/email/confirm")
    public ApiResponse<Void> confirmEmailChange(@AuthenticationPrincipal UserPrincipal principal,
                                               @Valid @RequestBody EmailCodeRequest body) {
        auth.changeEmail(principal.getUserId(), body.email(), body.code());
        return ApiResponse.success();
    }
}
