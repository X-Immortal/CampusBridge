package com.campusbridge.core.integration;

import com.campusbridge.core.common.ApiPaths;
import com.campusbridge.core.common.GlobalExceptionHandler;
import com.campusbridge.core.account.controller.VerificationController;
import com.campusbridge.core.account.entity.CampusVerification;
import com.campusbridge.core.account.enums.VerificationStatus;
import com.campusbridge.core.account.mapper.CampusVerificationMapper;
import com.campusbridge.core.account.mapper.UserMapper;
import com.campusbridge.core.file.service.FileService;
import com.campusbridge.core.account.security.IdentityCipher;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.mock.web.MockMultipartFile;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import com.campusbridge.core.account.service.impl.VerificationServiceImpl;
import com.campusbridge.core.account.entity.User;
import com.campusbridge.core.account.enums.UserRole;
import com.campusbridge.core.account.security.UserPrincipal;
import org.junit.jupiter.api.AfterEach;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.method.annotation.AuthenticationPrincipalArgumentResolver;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.dao.DataAccessResourceFailureException;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class TypedResponseErrorIntegrationTest {
    private static final String EMAIL_REQUEST = """
            {"realName":"Student","studentNumber":"12345678",
             "school":"Campus"}
            """;
    private CampusVerificationMapper verifications;
    private UserMapper users;
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        verifications = mock(CampusVerificationMapper.class);
        users = mock(UserMapper.class);
        UserPrincipal principal = new UserPrincipal(7L, null, UserRole.USER, true);
        SecurityContextHolder.getContext().setAuthentication(
                UsernamePasswordAuthenticationToken.authenticated(principal, null, principal.getAuthorities()));

        VerificationServiceImpl verificationService = new VerificationServiceImpl(
                verifications, users, mock(FileService.class), new IdentityCipher("test-only"),
                mock(ApplicationEventPublisher.class), new ApiPaths("/api/v1"));
        VerificationController verificationController = new VerificationController(verificationService);

        mvc = MockMvcBuilders.standaloneSetup(verificationController)
                .setCustomArgumentResolvers(new AuthenticationPrincipalArgumentResolver())
                .setControllerAdvice(new GlobalExceptionHandler())
                .addFilters(new com.campusbridge.filter.TraceIdFilter()).build();
    }

    @Test
    void invalidVerificationReturns400InsteadOfAccepted() throws Exception {
        mvc.perform(multipart("/verifications").file(new MockMultipartFile(
                        "data", "", "application/json", "{}".getBytes())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.data").doesNotExist())
                .andExpect(jsonPath("$.meta.requestId").isNotEmpty());
    }

    @Test
    void repeatedVerificationReturnsConflict() throws Exception {
        CampusVerification existing = new CampusVerification();
        existing.setStatus(VerificationStatus.VERIFIED);
        when(verifications.selectLatestByUserId(7L)).thenReturn(existing);
        when(users.selectByIdForUpdate(7L)).thenReturn(new User());
        mvc.perform(multipart("/verifications").file(new MockMultipartFile(
                        "data", "", "application/json", EMAIL_REQUEST.getBytes()))
                        .file(new MockMultipartFile("file", new byte[]{1})))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("VERIFICATION_SUBMISSION_NOT_ALLOWED"));
    }

    @Test
    void absentVerificationReturns404() throws Exception {
        mvc.perform(get("/verifications"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("VERIFICATION_NOT_FOUND"));
    }

    @Test
    void databaseConnectionFailureUsesInternalError() throws Exception {
        when(verifications.selectLatestByUserId(7L)).thenThrow(new DataAccessResourceFailureException("database down"));
        mvc.perform(get("/verifications"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.code").value("INTERNAL_ERROR"));
    }

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

}
