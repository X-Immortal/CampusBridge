package com.campusbridge.config;

import com.campusbridge.core.account.enums.UserRole;

import com.campusbridge.core.common.BusinessException;
import com.campusbridge.core.common.ErrorCode;
import com.campusbridge.core.common.ErrorResponse;
import com.campusbridge.core.account.security.JwtUserAuthenticationConverter;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.DispatcherType;
import java.util.Set;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfTokenRequestAttributeHandler;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.server.resource.web.DefaultBearerTokenResolver;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.csrf.CsrfException;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.AccessDeniedHandler;

@Configuration
@RequiredArgsConstructor
public class SecurityConfig {

    private static final String AUTH_PATH = "/api/v1/auth/**";

    private final JwtUserAuthenticationConverter jwtAuthenticationConverter;
    private final ObjectMapper objectMapper;

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public CookieCsrfTokenRepository csrfTokenRepository(
            @Value("${campusbridge.session.cookie-secure:true}") boolean secure) {
        var cookies = CookieCsrfTokenRepository.withHttpOnlyFalse();
        cookies.setCookieCustomizer(cookie -> cookie.secure(secure).sameSite("Strict").path("/"));
        return cookies;
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http, CookieCsrfTokenRepository csrfCookies)
            throws Exception {
        var authEndpoints = PathPatternRequestMatcher.withDefaults().matcher(AUTH_PATH);
        var bearer = new DefaultBearerTokenResolver();
        Set<String> cookieWrites = Set.of("/api/v1/auth/login", "/api/v1/auth/refresh", "/api/v1/auth/logout");
        http
                .csrf(csrf -> csrf.csrfTokenRepository(csrfCookies)
                        .csrfTokenRequestHandler(new CsrfTokenRequestAttributeHandler())
                        .requireCsrfProtectionMatcher(request -> "POST".equals(request.getMethod())
                                && cookieWrites.contains(request.getRequestURI().substring(
                                        request.getContextPath().length()))))
                .sessionManagement(sm -> sm.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .oauth2ResourceServer(resource -> resource
                        .bearerTokenResolver(request -> authEndpoints.matches(request) ? null : bearer.resolve(request))
                        .jwt(jwt -> jwt.jwtAuthenticationConverter(jwtAuthenticationConverter))
                        .authenticationEntryPoint(unauthorizedEntryPoint())
                        .accessDeniedHandler(accessDeniedHandler()))
                .exceptionHandling(ex -> ex.authenticationEntryPoint(unauthorizedEntryPoint())
                        .accessDeniedHandler(accessDeniedHandler()))
                .authorizeHttpRequests(auth -> {
                    auth.dispatcherTypeMatchers(DispatcherType.ASYNC).permitAll();
                    auth.requestMatchers(
                            AUTH_PATH,
                            "/ws/chat",
                            "/api/v1/home/**",
                            "/api/v1/content/**",
                            // CampusBridge 2.0：仅开放只读本体查询与 Schema 校验；助手、事件流与重载均要求 JWT。
                            "/api/ontology",
                            "/api/schema/**",
                            "/ai-demo",
                            "/ai-demo/**",
                            "/error",
                            "/",
                            "/index.html",
                            "/favicon.ico",
                            "/assets/**",
                            "/src/**",
                            "/*.js",
                            "/*.css",
                            "/*.png",
                            "/*.svg",
                            "/*.jpg"
                    ).permitAll();
                    auth.requestMatchers(HttpMethod.GET,
                            "/api/v1/posts/replied",
                            "/api/v1/posts/marked",
                            "/api/v1/users/me/profile"
                    ).authenticated();
                    auth.requestMatchers(HttpMethod.GET,
                            "/api/v1/tasks",
                            "/api/v1/tasks/*",
                            "/api/v1/posts",
                            "/api/v1/posts/*",
                            "/api/v1/users/*/profile",
                            "/api/v1/users/*/avatar",
                            "/api/v1/users/*/tasks",
                            "/api/v1/posts/*/images/*",
                            "/api/v1/users/*/review-summary",
                            "/api/v1/users/*/reviews"
                    ).permitAll();
                    auth.requestMatchers("/api/v1/admin/**").hasRole(UserRole.ADMIN.name());
                    auth.anyRequest().authenticated();
                })
                .formLogin(form -> form.disable())
                .httpBasic(basic -> basic.disable());
        return http.build();
    }

    @Bean
    public AuthenticationEntryPoint unauthorizedEntryPoint() {
        return (request, response, exception) -> {
            ErrorCode code = exception.getCause() instanceof BusinessException failure
                    && failure.getErrorCode() == ErrorCode.AUTH_SERVICE_UNAVAILABLE
                    ? ErrorCode.AUTH_SERVICE_UNAVAILABLE : ErrorCode.AUTHENTICATION_REQUIRED;
            writeError(response, code);
        };
    }

    @Bean
    public AccessDeniedHandler accessDeniedHandler() {
        return (request, response, exception) -> writeError(response,
                exception instanceof CsrfException ? ErrorCode.CSRF_VALIDATION_FAILED : ErrorCode.ACCESS_DENIED);
    }

    private void writeError(jakarta.servlet.http.HttpServletResponse response, ErrorCode code)
            throws java.io.IOException {
        response.setStatus(code.getHttpStatus().value());
        response.setContentType("application/json;charset=UTF-8");
        objectMapper.writeValue(response.getWriter(), ErrorResponse.of(code, code.getDefaultMessage(), null));
    }
}
