package com.campusbridge.config;

import com.campusbridge.account.security.JwtUserAuthenticationConverter;
import com.campusbridge.account.security.SecurityErrorHandler;
import jakarta.servlet.DispatcherType;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.web.util.matcher.OrRequestMatcher;
import org.springframework.security.web.util.matcher.RequestMatcher;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfTokenRequestAttributeHandler;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.server.resource.web.DefaultBearerTokenResolver;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
@EnableMethodSecurity
@EnableConfigurationProperties(SessionProperties.class)
@RequiredArgsConstructor
public class SecurityConfig {

    private static final PathPatternRequestMatcher.Builder PATH = PathPatternRequestMatcher.withDefaults();
    private static final RequestMatcher COOKIE_WRITES = new OrRequestMatcher(
            PATH.matcher(HttpMethod.POST, "/auth/login"),
            PATH.matcher(HttpMethod.POST, "/auth/refresh"),
            PATH.matcher(HttpMethod.POST, "/auth/logout"));
    private static final RequestMatcher PUBLIC_AUTH = new OrRequestMatcher(
            COOKIE_WRITES, PATH.matcher(HttpMethod.GET, "/auth/csrf"),
            PATH.matcher(HttpMethod.POST, "/auth/token/login"),
            PATH.matcher(HttpMethod.POST, "/auth/token/refresh"),
            PATH.matcher(HttpMethod.POST, "/auth/token/logout"),
            PATH.matcher(HttpMethod.POST, "/auth/register"),
            PATH.matcher(HttpMethod.POST, "/auth/register/send-code"),
            PATH.matcher(HttpMethod.POST, "/auth/register/verify-code"),
            PATH.matcher(HttpMethod.POST, "/auth/register/confirm"),
            PATH.matcher(HttpMethod.POST, "/auth/password/send-code"),
            PATH.matcher(HttpMethod.POST, "/auth/password/verify-code"),
            PATH.matcher(HttpMethod.POST, "/auth/password/confirm"),
            PATH.matcher(HttpMethod.POST, "/auth/password/reset"));

    private final JwtUserAuthenticationConverter jwtAuthenticationConverter;
    private final SecurityErrorHandler errors;

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public CookieCsrfTokenRepository csrfTokenRepository(SessionProperties properties) {
        var cookies = CookieCsrfTokenRepository.withHttpOnlyFalse();
        cookies.setCookieCustomizer(cookie -> cookie.secure(properties.isCookieSecure()).sameSite("Strict").path("/"));
        return cookies;
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http, CookieCsrfTokenRepository csrfCookies)
            throws Exception {
        var bearer = new DefaultBearerTokenResolver();
        http
                .csrf(csrf -> csrf.csrfTokenRepository(csrfCookies)
                        .csrfTokenRequestHandler(new CsrfTokenRequestAttributeHandler())
                        .requireCsrfProtectionMatcher(COOKIE_WRITES))
                .sessionManagement(sm -> sm.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .oauth2ResourceServer(resource -> resource
                        .bearerTokenResolver(request -> PUBLIC_AUTH.matches(request) ? null : bearer.resolve(request))
                        .jwt(jwt -> jwt.jwtAuthenticationConverter(jwtAuthenticationConverter))
                        .authenticationEntryPoint(errors)
                        .accessDeniedHandler(errors))
                .exceptionHandling(ex -> ex.authenticationEntryPoint(errors)
                        .accessDeniedHandler(errors))
                .authorizeHttpRequests(auth -> auth
                        .dispatcherTypeMatchers(DispatcherType.ASYNC, DispatcherType.ERROR).permitAll()
                        .requestMatchers(PUBLIC_AUTH).permitAll()
                        .requestMatchers(HttpMethod.GET, "/ws/chat",
                                "/home/recommendations", "/content",
                                "/tasks", "/tasks/{id:[0-9a-fA-F-]{36}}",
                                "/posts", "/posts/{id:[0-9a-fA-F-]{36}}", "/posts/tags/recommended",
                                "/posts/{id:[0-9a-fA-F-]{36}}/replies",
                                "/posts/{id:[0-9a-fA-F-]{36}}/replies/{replyId:[0-9a-fA-F-]{36}}/location",
                                "/posts/{id:[0-9a-fA-F-]{36}}/replies/{rootReplyId:[0-9a-fA-F-]{36}}/children",
                                "/posts/{id:[0-9a-fA-F-]{36}}/images/{fileId:[0-9a-fA-F-]{36}}",
                                "/users/{id:[0-9a-fA-F-]{36}}/profile", "/users/{id:[0-9a-fA-F-]{36}}/avatar",
                                "/users/{id:[0-9a-fA-F-]{36}}/posts",
                                "/users/{id:[0-9a-fA-F-]{36}}/tasks", "/users/{id:[0-9a-fA-F-]{36}}/review-summary",
                                "/users/{id:[0-9a-fA-F-]{36}}/following", "/users/{id:[0-9a-fA-F-]{36}}/followers",
                                "/users/{id:[0-9a-fA-F-]{36}}/reviews").permitAll()
                        .anyRequest().authenticated())
                .formLogin(form -> form.disable())
                .httpBasic(basic -> basic.disable());
        return http.build();
    }
}
