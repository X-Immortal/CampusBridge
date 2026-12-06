package com.campusbridge.core.account.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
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

@Tag(name = "账号安全")
@RestController
@RequestMapping("/api/v1/account")
@RequiredArgsConstructor
public class AccountController {
    private final AuthService auth;

    @PutMapping("/password")
    @Operation(summary = "修改登录密码")
    public ApiResponse<Void> changePassword(@Parameter(hidden = true) @AuthenticationPrincipal UserPrincipal principal,
                                           @Valid @RequestBody ChangePasswordRequest body) {
        auth.changePassword(principal.getUserId(), principal.getSid(), body.oldPassword(), body.newPassword());
        return ApiResponse.success();
    }

    @PutMapping("/email")
    @Operation(summary = "发送邮箱换绑验证码")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", useReturnTypeSchema = true)
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "429")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "502")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "503")
    public ApiResponse<Void> sendEmailChangeCode(
            @Parameter(hidden = true) @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody EmailRequest body, HttpServletRequest request) {
        auth.sendCode(CodePurpose.CHANGE_EMAIL, principal.getUserId(), body.email(), request.getRemoteAddr());
        return ApiResponse.success();
    }

    @PutMapping("/email/confirm")
    @Operation(summary = "确认换绑邮箱")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", useReturnTypeSchema = true)
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "503")
    public ApiResponse<Void> confirmEmailChange(
            @Parameter(hidden = true) @AuthenticationPrincipal UserPrincipal principal,
                                               @Valid @RequestBody EmailCodeRequest body) {
        auth.changeEmail(principal.getUserId(), body.email(), body.code());
        return ApiResponse.success();
    }
}
