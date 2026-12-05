package com.campusbridge.core.integration;

import com.campusbridge.core.account.dto.request.RegisterRequest;
import com.campusbridge.core.account.entity.User;
import com.campusbridge.core.account.enums.UserRole;
import com.campusbridge.core.account.mapper.UserMapper;
import com.campusbridge.core.account.service.AuthService;
import com.campusbridge.core.community.service.PostService;
import com.campusbridge.core.account.security.JwtTokenIssuer;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.redis.RedisConnectionFailureException;
import org.springframework.http.MediaType;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import javax.crypto.spec.SecretKeySpec;
import com.nimbusds.jose.jwk.source.ImmutableSecret;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = "security.jwt.required=false")
@AutoConfigureMockMvc
@ActiveProfiles("test")
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class AuthControllerIntegrationTest extends AuthenticatedSessionFixture {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private AuthService authService;

    @MockitoBean
    private UserMapper userMapper;

    @MockitoBean
    private PostService postService;

    @Autowired
    private JwtTokenIssuer tokens;

    @Autowired
    private JwtEncoder encoder;

    @Test
    void registerReturnsUnifiedCreatedResponse() throws Exception {
        when(authService.register(any(RegisterRequest.class))).thenReturn(100L);

        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("X-Trace-Id", "auth-registration")
                        .content("""
                                {
                                  "nickname": "Alice",
                                  "password": "Campus@12345",
                                  "email": "alice@example.edu.cn",
                                  "code": "123456"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.code").value("SUCCESS"))
                .andExpect(jsonPath("$.message").value("OK"))
                .andExpect(jsonPath("$.data").value(100))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.header()
                        .string("X-Trace-Id", "auth-registration"))
                .andExpect(jsonPath("$.meta.requestId").value("auth-registration"));
    }

    @Test
    void protectedEndpointRejectsMissingJwt() throws Exception {
        mockMvc.perform(get("/api/v1/users/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("AUTHENTICATION_REQUIRED"))
                .andExpect(jsonPath("$.message").value("请登录后再操作"));
    }
    @Test
    void frameworkErrorsUseSharedEnvelopeAndTraceHeader() throws Exception {
        mockMvc.perform(get("/api/v1/auth/nonexistent").header("X-Trace-Id", "missing-route"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"))
                .andExpect(jsonPath("$.meta.requestId").value("missing-route"));
        mockMvc.perform(get("/api/v1/auth/login"))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(jsonPath("$.code").value("METHOD_NOT_ALLOWED"));
    }

    @Test
    void accessTokenAuthenticatesOrdinaryRequestsDuringRedisUnavailability() throws Exception {
        User user = stubUser("USER", 1);
        when(userMapper.selectById(100L)).thenReturn(user);
        when(refreshSessions.active(100L, SESSION))
                .thenThrow(new RedisConnectionFailureException("connection refused"));
        mockMvc.perform(get("/api/v1/users/me")
                        .header("Authorization", "Bearer " + tokens.issueAccessToken(100L, UserRole.USER, SESSION)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(100));
        verifyNoInteractions(refreshSessions);
    }

    @Test
    void refreshTokenCannotAuthenticateProtectedRequest() throws Exception {
        mockMvc.perform(put("/api/v1/account/password")
                        .header("Authorization", "Bearer " + "100." + SESSION + ".opaque-refresh-secret")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"oldPassword\":\"before123\",\"newPassword\":\"after123\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.meta.requestId").exists());
    }

    @Test
    void legacyRefreshTokenCannotAuthenticateProtectedRequest() throws Exception {
        mockMvc.perform(get("/api/v1/users/me")
                        .header("Authorization", "Bearer " + legacyToken(null)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void accessTokenWithoutSessionCannotAuthenticate() throws Exception {
        mockMvc.perform(get("/api/v1/users/me").header("Authorization", "Bearer " + legacyToken("USER")))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void disabledAccountCannotUsePreviouslyIssuedAccessToken() throws Exception {
        stubUser("USER", 0);
        mockMvc.perform(get("/api/v1/users/me")
                        .header("Authorization", "Bearer " + tokens.issueAccessToken(100L, UserRole.USER, SESSION)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void missingAccountCannotUseAccessToken() throws Exception {
        mockMvc.perform(get("/api/v1/users/me")
                        .header("Authorization", "Bearer " + tokens.issueAccessToken(100L, UserRole.USER, SESSION)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void previousAdminTokenCannotBypassCurrentRole() throws Exception {
        stubUser("USER", 1);
        mockMvc.perform(get("/api/v1/admin/dashboard/summary")
                        .header("Authorization", "Bearer " + tokens.issueAccessToken(100L, UserRole.ADMIN, SESSION)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"))
                .andExpect(jsonPath("$.meta.requestId").exists());
    }

    @Test
    void refreshTokenOnPublicEndpointIsRejected() throws Exception {
        mockMvc.perform(get("/api/v1/posts/10")
                        .header("Authorization", "Bearer " + "100." + SESSION + ".opaque-refresh-secret"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("AUTHENTICATION_REQUIRED"));
        verifyNoInteractions(postService);
    }

    @Test
    void malformedPathParameterReturnsValidationError() throws Exception {
        mockMvc.perform(get("/api/v1/users/not-a-number/profile"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"));
    }

    @Test
    void missingUploadPartReturnsValidationError() throws Exception {
        stubUser("USER", 1);
        mockMvc.perform(multipart("/api/v1/users/me/avatar")
                        .header("Authorization", "Bearer " + tokens.issueAccessToken(100L, UserRole.USER, SESSION)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"));
    }

    @Test
    void concurrentRegistrationDuplicateReturnsConflictWithoutDatabaseDetails() throws Exception {
        when(authService.register(any())).thenThrow(new DuplicateKeyException("private database detail"));
        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON).content("""
                                {"nickname":"Alice","password":"pass12345",
                                 "email":"alice@example.edu.cn","code":"123456"}
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("RESOURCE_CONFLICT"))
                .andExpect(jsonPath("$.errors").isEmpty());
    }

    private User stubUser(String role, int enabled) {
        User user = new User();
        user.setId(100L);
        user.setRole(UserRole.valueOf(role));
        user.setEnabled(enabled);
        when(userMapper.selectSessionIdentity(100L)).thenReturn(user);
        return user;
    }

    private String legacyToken(String role) {
        var claims = JwtClaimsSet.builder().subject("100").claim("accountId", 100L)
                .expiresAt(Instant.now().plusSeconds(60));
        if (role != null) {
            claims.claim("role", role);
        }
        return encode(encoder, claims.build());
    }

    @ParameterizedTest
    @ValueSource(strings = {"malformed", "expired", "not-yet-valid", "wrong-signature",
            "mismatched-account", "missing-expiry", "unknown-type"})
    void invalidTokensAreRejectedByResourceServer(String scenario) throws Exception {
        Instant now = Instant.now();
        var claims = JwtClaimsSet.builder().subject("100").claim("accountId", 100L)
                .claim("tokenType", "ACCESS").claim("sid", SESSION).issuedAt(now.minusSeconds(600))
                .expiresAt(now.plusSeconds(300));
        JwtEncoder signingEncoder = encoder;
        switch (scenario) {
            case "expired" -> claims.expiresAt(now.minusSeconds(300));
            case "not-yet-valid" -> claims.notBefore(now.plusSeconds(120));
            case "wrong-signature" -> signingEncoder = new NimbusJwtEncoder(new ImmutableSecret<>(
                    new SecretKeySpec("different-test-secret-at-least-32-bytes"
                            .getBytes(StandardCharsets.UTF_8), "HmacSHA256")));
            case "mismatched-account" -> claims.subject("101");
            case "missing-expiry" -> claims.claims(values -> values.remove("exp"));
            case "unknown-type" -> claims.claim("tokenType", "UNKNOWN");
            default -> { }
        }
        String token = scenario.equals("malformed") ? "not-a-jwt" : encode(signingEncoder, claims.build());
        mockMvc.perform(get("/api/v1/users/me").header("Authorization", "Bearer " + token))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("AUTHENTICATION_REQUIRED"));
        verifyNoInteractions(userMapper);
    }

    private String encode(JwtEncoder signingEncoder, JwtClaimsSet claims) {
        return signingEncoder.encode(JwtEncoderParameters.from(
                JwsHeader.with(MacAlgorithm.HS256).build(), claims)).getTokenValue();
    }
}
