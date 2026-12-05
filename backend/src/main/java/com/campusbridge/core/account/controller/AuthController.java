package com.campusbridge.core.account.controller;

import com.campusbridge.core.account.channel.CodePurpose;
import com.campusbridge.core.account.dto.request.EmailRequest;
import com.campusbridge.core.account.dto.request.LoginRequest;
import com.campusbridge.core.account.dto.request.RegisterRequest;
import com.campusbridge.core.account.dto.request.ResetPasswordRequest;
import com.campusbridge.core.account.dto.view.LoginView;
import com.campusbridge.core.account.service.AuthService;
import com.campusbridge.core.common.ApiResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
public class AuthController {
    private static final String COOKIE = "CB-REFRESH";
    private final AuthService auth;
    private final CookieCsrfTokenRepository csrfTokens;

    @Value("${campusbridge.session.cookie-secure:true}")
    private boolean cookieSecure;

    @GetMapping("/csrf")
    public ApiResponse<String> csrf(CsrfToken token, HttpServletResponse response) {
        noStore(response);
        return ApiResponse.success(token.getToken());
    }

    @PostMapping("/register/send-code")
    public ApiResponse<Void> registrationCode(@Valid @RequestBody EmailRequest body, HttpServletRequest request) {
        auth.sendCode(CodePurpose.REGISTER, 0, body.email(), request.getRemoteAddr());
        return ApiResponse.success();
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<Long> register(@Valid @RequestBody RegisterRequest body) {
        return ApiResponse.success(auth.register(body));
    }

    @PostMapping("/login")
    public ApiResponse<LoginView> login(@Valid @RequestBody LoginRequest body,
                                        @CookieValue(name = COOKIE, required = false) String raw,
                                        HttpServletRequest request, HttpServletResponse response) {
        noStore(response);
        var session = auth.login(body.email(), body.password(), raw);
        csrfTokens.saveToken(null, request, response);
        return issued(session, response);
    }

    @PostMapping("/refresh")
    public ApiResponse<LoginView> refresh(@CookieValue(name = COOKIE, required = false) String raw,
                                          HttpServletResponse response) {
        noStore(response);
        return issued(auth.refresh(raw), response);
    }

    private ApiResponse<LoginView> issued(AuthService.Session session, HttpServletResponse response) {
        response.addHeader(HttpHeaders.SET_COOKIE, cookie(session.credential().cookie(),
                session.credential().remainingSeconds()));
        return ApiResponse.success(session.view());
    }

    @PostMapping("/logout")
    public ApiResponse<Void> logout(@CookieValue(name = COOKIE, required = false) String raw,
                                    HttpServletRequest request, HttpServletResponse response) {
        noStore(response);
        auth.logout(raw);
        response.addHeader(HttpHeaders.SET_COOKIE, cookie("", 0));
        csrfTokens.saveToken(null, request, response);
        return ApiResponse.success();
    }

    private void noStore(HttpServletResponse response) {
        response.setHeader(HttpHeaders.CACHE_CONTROL, "no-store");
    }

    private String cookie(String value, long ttl) {
        return ResponseCookie.from(COOKIE, value).path("/api/v1/auth").secure(cookieSecure).httpOnly(true)
                .sameSite("Strict").maxAge(ttl).build().toString();
    }

    @PostMapping("/password/send-code")
    public ApiResponse<Void> resetCode(@Valid @RequestBody EmailRequest body, HttpServletRequest request) {
        auth.sendCode(CodePurpose.RESET_PASSWORD, 0, body.email(), request.getRemoteAddr());
        return ApiResponse.success();
    }

    @PostMapping("/password/reset")
    public ApiResponse<Void> reset(@Valid @RequestBody ResetPasswordRequest body) {
        auth.resetPassword(body.email(), body.code(), body.newPassword());
        return ApiResponse.success();
    }
}
