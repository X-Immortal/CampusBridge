package com.campusbridge.account.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.headers.Header;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.tags.Tag;
import com.campusbridge.account.channel.CodePurpose;
import com.campusbridge.account.dto.request.ConfirmPasswordResetRequest;
import com.campusbridge.account.dto.request.ConfirmRegistrationRequest;
import com.campusbridge.account.dto.request.EmailCodeRequest;
import com.campusbridge.account.dto.request.EmailRequest;
import com.campusbridge.account.dto.request.LoginRequest;
import com.campusbridge.account.dto.request.RegisterRequest;
import com.campusbridge.account.dto.request.ResetPasswordRequest;
import com.campusbridge.account.dto.request.TokenLoginRequest;
import com.campusbridge.account.dto.request.TokenLogoutRequest;
import com.campusbridge.account.dto.request.TokenRefreshRequest;
import com.campusbridge.account.dto.view.LoginView;
import com.campusbridge.account.dto.view.PasswordResetView;
import com.campusbridge.account.dto.view.RegistrationTokenView;
import com.campusbridge.account.dto.view.TokenLoginView;
import com.campusbridge.account.security.SessionCookie;
import com.campusbridge.account.service.AuthService;
import com.campusbridge.common.web.ApiResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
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
@RequestMapping("/auth")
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
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "409", description = "邮箱已注册")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "429")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "502")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "503")
    public ApiResponse<Void> registrationCode(@Valid @RequestBody EmailRequest body, HttpServletRequest request) {
        auth.sendCode(CodePurpose.REGISTER, null, body.email(), request.getRemoteAddr());
        return ApiResponse.success();
    }

    @PostMapping("/register/verify-code")
    @Operation(summary = "验证邮箱并签发一次性注册凭证")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", useReturnTypeSchema = true,
            headers = @Header(name = HttpHeaders.CACHE_CONTROL,
                    schema = @Schema(type = "string", allowableValues = "no-store")))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "409", description = "邮箱已注册")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "503")
    public ApiResponse<RegistrationTokenView> verifyRegistrationCode(@Valid @RequestBody EmailCodeRequest body,
                                                                    HttpServletResponse response) {
        noStore(response);
        return ApiResponse.success(new RegistrationTokenView(auth.verifyRegistrationCode(body.email(), body.code())));
    }

    @PostMapping("/register/confirm")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "使用一次性注册凭证创建账号")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "201", useReturnTypeSchema = true)
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "409", description = "邮箱已注册")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "422")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "503")
    public ApiResponse<UUID> confirmRegistration(@Valid @RequestBody ConfirmRegistrationRequest body) {
        return ApiResponse.success(auth.confirmRegistration(body));
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "注册账号")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "409", description = "邮箱已注册")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "422")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "500")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "503")
    public ApiResponse<UUID> register(@Valid @RequestBody RegisterRequest body) {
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

    @PostMapping(value = "/token/login", consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "原生客户端登录并建立刷新会话",
            description = "传入原 refreshToken 可在登录成功后撤销对应的旧会话。")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", useReturnTypeSchema = true,
            headers = @Header(name = HttpHeaders.CACHE_CONTROL,
                    schema = @Schema(type = "string", allowableValues = "no-store")))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401", description = "凭据错误或账号已禁用")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "429")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "503")
    public ApiResponse<TokenLoginView> tokenLogin(@Valid @RequestBody TokenLoginRequest body,
                                                  HttpServletResponse response) {
        noStore(response);
        return issuedToken(auth.login(body.email(), body.password(), body.refreshToken()));
    }

    @PostMapping(value = "/token/refresh", consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "轮换原生客户端刷新令牌",
            description = "已消费的刷新令牌被再次使用时撤销对应会话。")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", useReturnTypeSchema = true,
            headers = @Header(name = HttpHeaders.CACHE_CONTROL,
                    schema = @Schema(type = "string", allowableValues = "no-store")))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401",
            description = "刷新令牌无效、过期、被重放或账号已禁用")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "503")
    public ApiResponse<TokenLoginView> tokenRefresh(@Valid @RequestBody TokenRefreshRequest body,
                                                    HttpServletResponse response) {
        noStore(response);
        return issuedToken(auth.refresh(body.refreshToken()));
    }

    @PostMapping(value = "/token/logout", consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "撤销原生客户端刷新会话",
            description = "缺失、无效或过期的刷新令牌均返回成功。")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", useReturnTypeSchema = true,
            headers = @Header(name = HttpHeaders.CACHE_CONTROL,
                    schema = @Schema(type = "string", allowableValues = "no-store")))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "503")
    public ApiResponse<Void> tokenLogout(@RequestBody(required = false) TokenLogoutRequest body,
                                         HttpServletResponse response) {
        noStore(response);
        auth.logout(body == null ? null : body.refreshToken());
        return ApiResponse.success();
    }

    private ApiResponse<TokenLoginView> issuedToken(AuthService.Session session) {
        return ApiResponse.success(new TokenLoginView(session.view().accessToken(), session.view().expiresIn(),
                session.credential().cookie(), session.credential().remainingSeconds()));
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
        auth.sendCode(CodePurpose.RESET_PASSWORD, null, body.email(), request.getRemoteAddr());
        return ApiResponse.success();
    }

    @PostMapping("/password/verify-code")
    @Operation(summary = "验证邮箱并签发一次性密码重置凭证")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", useReturnTypeSchema = true,
            headers = @Header(name = HttpHeaders.CACHE_CONTROL,
                    schema = @Schema(type = "string", allowableValues = "no-store")))
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "503")
    public ApiResponse<PasswordResetView> verifyResetCode(@Valid @RequestBody EmailCodeRequest body,
                                                          HttpServletResponse response) {
        noStore(response);
        return ApiResponse.success(new PasswordResetView(auth.verifyResetCode(body.email(), body.code())));
    }

    @PostMapping("/password/confirm")
    @Operation(summary = "使用一次性凭证设置新密码")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", useReturnTypeSchema = true)
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "503")
    public ApiResponse<Void> confirmPasswordReset(@Valid @RequestBody ConfirmPasswordResetRequest body) {
        auth.confirmPasswordReset(body.email(), body.resetToken(), body.newPassword());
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
