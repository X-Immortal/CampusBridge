package com.campusbridge.core.account.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import com.campusbridge.core.account.channel.CodePurpose;
import com.campusbridge.core.account.dto.request.EmailRequest;
import com.campusbridge.core.account.dto.request.LoginRequest;
import com.campusbridge.core.account.dto.request.RegisterRequest;
import com.campusbridge.core.account.dto.request.ResetPasswordRequest;
import com.campusbridge.core.account.dto.view.LoginView;
import com.campusbridge.core.account.security.SessionCookie;
import com.campusbridge.core.account.service.AuthService;
import com.campusbridge.core.common.ApiResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "登录与注册")
@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
public class AuthController {
    private final AuthService auth;
    private final CookieCsrfTokenRepository csrfTokens;
    private final SessionCookie sessionCookie;

    @GetMapping("/csrf")
    @Operation(summary = "获取认证请求所需的 CSRF 凭据")
    public ApiResponse<String> csrf(
            @Parameter(hidden = true) CsrfToken token, HttpServletResponse response) {
        noStore(response);
        return ApiResponse.success(token.getToken());
    }

    @PostMapping("/register/send-code")
    @Operation(summary = "发送注册验证码")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", useReturnTypeSchema = true)
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "429")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "502")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "503")
    public ApiResponse<Void> registrationCode(@Valid @RequestBody EmailRequest body, HttpServletRequest request) {
        auth.sendCode(CodePurpose.REGISTER, 0, body.email(), request.getRemoteAddr());
        return ApiResponse.success();
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "注册账号")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "409")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "500")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "503")
    public ApiResponse<Long> register(@Valid @RequestBody RegisterRequest body) {
        return ApiResponse.success(auth.register(body));
    }

    @PostMapping("/login")
    @Operation(summary = "登录并建立刷新会话")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", useReturnTypeSchema = true)
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401", description = "凭据错误或账号已禁用")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "429")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "503")
    public ApiResponse<LoginView> login(@Valid @RequestBody LoginRequest body,
                                        @CookieValue(name = SessionCookie.NAME, required = false) String raw,
                                        HttpServletRequest request, HttpServletResponse response) {
        noStore(response);
        var session = auth.login(body.email(), body.password(), raw);
        csrfTokens.saveToken(null, request, response);
        return issued(session, response);
    }

    @PostMapping("/refresh")
    @Operation(summary = "轮换刷新凭据并签发访问令牌")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", useReturnTypeSchema = true)
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "503")
    public ApiResponse<LoginView> refresh(@CookieValue(name = SessionCookie.NAME, required = false) String raw,
                                          HttpServletResponse response) {
        noStore(response);
        return issued(auth.refresh(raw), response);
    }

    private ApiResponse<LoginView> issued(AuthService.Session session, HttpServletResponse response) {
        sessionCookie.write(response, session.credential().cookie(), session.credential().remainingSeconds());
        return ApiResponse.success(session.view());
    }

    @PostMapping("/logout")
    @Operation(summary = "退出登录并撤销刷新会话")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", useReturnTypeSchema = true)
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "503")
    public ApiResponse<Void> logout(@CookieValue(name = SessionCookie.NAME, required = false) String raw,
                                    HttpServletRequest request, HttpServletResponse response) {
        noStore(response);
        auth.logout(raw);
        sessionCookie.clear(response);
        csrfTokens.saveToken(null, request, response);
        return ApiResponse.success();
    }

    private void noStore(HttpServletResponse response) {
        response.setHeader(HttpHeaders.CACHE_CONTROL, "no-store");
    }

    @PostMapping("/password/send-code")
    @Operation(summary = "发送密码重置验证码")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", useReturnTypeSchema = true)
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "429")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "502")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "503")
    public ApiResponse<Void> resetCode(@Valid @RequestBody EmailRequest body, HttpServletRequest request) {
        auth.sendCode(CodePurpose.RESET_PASSWORD, 0, body.email(), request.getRemoteAddr());
        return ApiResponse.success();
    }

    @PostMapping("/password/reset")
    @Operation(summary = "重置密码")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", useReturnTypeSchema = true)
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "503")
    public ApiResponse<Void> reset(@Valid @RequestBody ResetPasswordRequest body) {
        auth.resetPassword(body.email(), body.code(), body.newPassword());
        return ApiResponse.success();
    }
}
