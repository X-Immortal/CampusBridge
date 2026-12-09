package com.campusbridge.config;

import com.campusbridge.core.account.security.JwtUserAuthenticationConverter;
import com.campusbridge.core.account.security.SecurityErrorHandler;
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
            PATH.matcher(HttpMethod.POST, "/api/v1/auth/login"),
            PATH.matcher(HttpMethod.POST, "/api/v1/auth/refresh"),
            PATH.matcher(HttpMethod.POST, "/api/v1/auth/logout"));
    private static final RequestMatcher PUBLIC_AUTH = new OrRequestMatcher(
            COOKIE_WRITES, PATH.matcher(HttpMethod.GET, "/api/v1/auth/csrf"),
            PATH.matcher(HttpMethod.POST, "/api/v1/auth/register"),
            PATH.matcher(HttpMethod.POST, "/api/v1/auth/register/send-code"),
            PATH.matcher(HttpMethod.POST, "/api/v1/auth/password/send-code"),
            PATH.matcher(HttpMethod.POST, "/api/v1/auth/password/reset"));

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
                        .requestMatchers(HttpMethod.POST, "/api/schema/validate").permitAll()
                        .requestMatchers(HttpMethod.GET, "/ai-demo", "/ai-demo/**", "/api/ontology", "/ws/chat",
                                "/api/v1/home/recommendations", "/api/v1/content",
                                "/api/v1/tasks", "/api/v1/tasks/{id:[0-9]+}",
                                "/api/v1/posts", "/api/v1/posts/{id:[0-9]+}", "/api/v1/posts/tags/recommended",
                                "/api/v1/posts/{id:[0-9]+}/replies",
                                "/api/v1/posts/{id:[0-9]+}/replies/{rootReplyId:[0-9]+}/children",
                                "/api/v1/posts/{id:[0-9]+}/images/{fileId:[0-9]+}",
                                "/api/v1/users/{id:[0-9]+}/profile", "/api/v1/users/{id:[0-9]+}/avatar",
                                "/api/v1/users/{id:[0-9]+}/posts",
                                "/api/v1/users/{id:[0-9]+}/tasks", "/api/v1/users/{id:[0-9]+}/review-summary",
                                "/api/v1/users/{id:[0-9]+}/following", "/api/v1/users/{id:[0-9]+}/followers",
                                "/api/v1/users/{id:[0-9]+}/reviews").permitAll()
                        .anyRequest().authenticated())
                .formLogin(form -> form.disable())
                .httpBasic(basic -> basic.disable());
        return http.build();
    }
}
