package com.campusbridge.core.integration;

import com.campusbridge.core.common.GlobalExceptionHandler;
import com.campusbridge.core.account.controller.VerificationController;
import com.campusbridge.core.account.entity.CampusVerification;
import com.campusbridge.core.account.enums.VerificationStatus;
import com.campusbridge.core.account.mapper.CampusVerificationMapper;
import com.campusbridge.core.account.mapper.UserMapper;
import com.campusbridge.core.file.service.FileService;
import com.campusbridge.core.account.service.EmailVerificationCodeSender;
import com.campusbridge.core.account.service.impl.VerificationServiceImpl;
import com.campusbridge.core.account.entity.User;
import com.campusbridge.core.account.enums.UserRole;
import com.campusbridge.core.account.security.UserPrincipal;
import org.junit.jupiter.api.AfterEach;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.method.annotation.AuthenticationPrincipalArgumentResolver;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class TypedResponseErrorIntegrationTest {
    private static final String EMAIL_REQUEST = """
            {"method":"CAMPUS_EMAIL","realName":"Student","studentNumber":"12345678",
             "school":"Campus","campusEmail":"student@campus.edu.cn"}
            """;
    private CampusVerificationMapper verifications;
    private EmailVerificationCodeSender sender;
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        verifications = mock(CampusVerificationMapper.class);
        sender = mock(EmailVerificationCodeSender.class);
        User user = new User();
        user.setId(7L);
        user.setRole(UserRole.USER);
        user.setEnabled(1);
        UserPrincipal principal = new UserPrincipal(user);
        SecurityContextHolder.getContext().setAuthentication(
                UsernamePasswordAuthenticationToken.authenticated(principal, null, principal.getAuthorities()));

        VerificationServiceImpl verificationService = new VerificationServiceImpl(
                verifications, sender, mock(UserMapper.class), mock(FileService.class));
        ReflectionTestUtils.setField(verificationService, "emailCodeSecret", "test-only-secret");
        VerificationController verificationController = new VerificationController(verificationService);

        mvc = MockMvcBuilders.standaloneSetup(verificationController)
                .setCustomArgumentResolvers(new AuthenticationPrincipalArgumentResolver())
                .setControllerAdvice(new GlobalExceptionHandler()).build();
    }

    @Test
    void invalidVerificationReturns400InsteadOfAccepted() throws Exception {
        mvc.perform(post("/api/v1/verifications").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VERIFY_001_INVALID_INPUT"))
                .andExpect(jsonPath("$.data").doesNotExist())
                .andExpect(jsonPath("$.meta.requestId").isNotEmpty());
    }

    @Test
    void repeatedVerificationReturnsConflict() throws Exception {
        CampusVerification existing = new CampusVerification();
        existing.setStatus(VerificationStatus.VERIFIED);
        when(verifications.selectLatestByUserId(7L)).thenReturn(existing);
        mvc.perform(post("/api/v1/verifications").contentType(MediaType.APPLICATION_JSON).content(EMAIL_REQUEST))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("VERIFY_002_ALREADY_PENDING_OR_VERIFIED"));
    }

    @Test
    void absentVerificationReturns404() throws Exception {
        mvc.perform(get("/api/v1/verifications"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("VERIFY_004_NOT_FOUND"));
    }

    @Test
    void emailFailureReturns502InsteadOfAccepted() throws Exception {
        when(sender.isDeliveryRequired()).thenReturn(true);
        mvc.perform(post("/api/v1/verifications").contentType(MediaType.APPLICATION_JSON).content(EMAIL_REQUEST))
                .andExpect(status().isBadGateway())
                .andExpect(jsonPath("$.code").value("VERIFY_005_EMAIL_SEND_FAILED"));
    }

    @Test
    void verificationSuccessPreservesOptionalFieldVisibility() throws Exception {
        when(sender.sendCode(any(), any(), any())).thenReturn(true);
        when(verifications.insert(any(CampusVerification.class))).thenAnswer(call -> {
            CampusVerification entity = call.getArgument(0);
            entity.setId(10L);
            return 1;
        });
        mvc.perform(post("/api/v1/verifications").contentType(MediaType.APPLICATION_JSON).content(EMAIL_REQUEST))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.data.id").value(10))
                .andExpect(jsonPath("$.data.status").value("PENDING"))
                .andExpect(jsonPath("$.data.campusEmail").value("student@campus.edu.cn"))
                .andExpect(jsonPath("$.data.emailDelivery").value("SENT"))
                .andExpect(jsonPath("$.data.debugCode").doesNotExist())
                .andExpect(jsonPath("$.data.evidenceUrl").doesNotExist());
    }

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

}
