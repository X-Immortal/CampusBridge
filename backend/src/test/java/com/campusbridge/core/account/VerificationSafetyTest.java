package com.campusbridge.core.account;

import com.campusbridge.core.common.BusinessException;
import com.campusbridge.core.common.ErrorCode;
import com.campusbridge.core.account.dto.request.ConfirmEmailVerificationRequest;
import com.campusbridge.core.account.dto.request.CreateVerificationRequest;
import com.campusbridge.core.account.dto.view.VerificationSubmissionView;
import com.campusbridge.core.account.entity.CampusVerification;
import com.campusbridge.core.account.enums.VerificationMethod;
import com.campusbridge.core.account.enums.UserRole;
import com.campusbridge.core.account.entity.User;
import com.campusbridge.core.file.service.FileService;
import com.campusbridge.core.file.enums.FilePurpose;
import com.campusbridge.core.file.entity.StoredFile;
import com.campusbridge.core.account.mapper.UserMapper;
import org.springframework.mock.web.MockMultipartFile;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import com.campusbridge.core.account.enums.VerificationStatus;
import com.campusbridge.core.account.mapper.CampusVerificationMapper;
import com.campusbridge.core.account.service.EmailVerificationCodeSender;
import com.campusbridge.core.account.service.impl.VerificationServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class VerificationSafetyTest {
    private CampusVerificationMapper mapper;
    private VerificationServiceImpl verification;
    private EmailVerificationCodeSender sender;
    private UserMapper users;
    private FileService files;

    @BeforeEach
    void setUp() {
        mapper = mock(CampusVerificationMapper.class);
        sender = mock(EmailVerificationCodeSender.class);
        users = mock(UserMapper.class);
        files = mock(FileService.class);
        verification = new VerificationServiceImpl(mapper, sender, users, files);
        ReflectionTestUtils.setField(verification, "emailCodeSecret", "test-only-secret");
    }

    @Test
    void disabledEmailWithoutExplicitDebugModeCannotCreateChallenge() {
        assertThatThrownBy(() -> verification.submit(7L, emailRequest()))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.VERIFY_005_EMAIL_SEND_FAILED);
        verify(mapper, never()).insert(any(CampusVerification.class));
    }

    @Test
    void explicitDebugModeReturnsCodeButReadDoesNotExposeChallengeHash() {
        when(sender.isDebugCodeEnabled()).thenReturn(true);
        when(mapper.insert(any(CampusVerification.class))).thenAnswer(invocation -> {
            CampusVerification entity = invocation.getArgument(0);
            entity.setId(1L);
            when(mapper.selectLatestByUserId(7L)).thenReturn(entity);
            return 1;
        });
        VerificationSubmissionView result = verification.submit(7L, emailRequest());
        assertThat(result.debugCode()).matches("\\d{6}");
        assertThat(verification.getMyLatest(7L).getEvidenceUrl()).isEqualTo("student@campus.edu.cn");
    }

    @Test
    void reviewLostRaceReturnsFailureInsteadOfReportingApproval() {
        when(mapper.selectById(1L)).thenReturn(pending());
        when(mapper.updatePending(any())).thenReturn(0);
        assertThatThrownBy(() -> verification.review(99L, 1L, true, null))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.COMMON_003_CONFLICT);
    }

    @Test
    void resendSaveFailureIsNotReportedAsMissingPendingVerification() {
        when(sender.isDebugCodeEnabled()).thenReturn(true);
        when(mapper.insert(any(CampusVerification.class))).thenAnswer(call -> {
            CampusVerification entity = call.getArgument(0);
            entity.setId(1L);
            when(mapper.selectLatestByUserId(7L)).thenReturn(entity);
            return 1;
        });
        verification.submit(7L, emailRequest());
        when(mapper.updatePending(any())).thenReturn(0);
        assertThatThrownBy(() -> verification.resendEmailCode(7L))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.VERIFY_003_SUBMIT_FAILED);
    }

    @Test
    void incorrectEmailCodeCannotCompleteVerification() {
        when(sender.isDebugCodeEnabled()).thenReturn(true);
        when(mapper.insert(any(CampusVerification.class))).thenAnswer(call -> {
            CampusVerification entity = call.getArgument(0);
            entity.setId(1L);
            when(mapper.selectLatestByUserId(7L)).thenReturn(entity);
            return 1;
        });
        var submitted = verification.submit(7L, emailRequest());
        ConfirmEmailVerificationRequest request = new ConfirmEmailVerificationRequest();
        request.setCode(submitted.debugCode().equals("000000") ? "111111" : "000000");
        assertThatThrownBy(() -> verification.confirmEmail(7L, request))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.VERIFY_008_EMAIL_CODE_MISMATCH);
        verify(mapper, never()).updatePending(any());
    }

    @Test
    void privateImageRequiresOwnerOrAdministrator() {
        when(mapper.selectById(1L)).thenReturn(pending());
        assertThatThrownBy(() -> verification.readImage(8L, UserRole.USER, 1L))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.MOD_001_PERMISSION_DENIED);
        verify(files, never()).read(any());
        verification.readImage(7L, UserRole.USER, 1L);
        verification.readImage(99L, UserRole.ADMIN, 1L);
        verify(files, org.mockito.Mockito.times(2)).read(20L);
    }

    @Test
    void imageMustBeUploadedWithVerificationInsteadOfJsonOnly() {
        CreateVerificationRequest request = emailRequest();
        request.setMethod(VerificationMethod.STUDENT_CARD_IMAGE);
        assertThatThrownBy(() -> verification.submit(7L, request))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.VERIFY_001_INVALID_INPUT);
        assertThatThrownBy(() -> verification.submitImage(7L, request, List.of()))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.VERIFY_001_INVALID_INPUT);
        verify(files, never()).save(any(), any(), any());
    }

    @Test
    void imageSubmissionUsesSavedFileReferenceAndStaysPending() {
        CreateVerificationRequest request = emailRequest();
        request.setMethod(VerificationMethod.STUDENT_CARD_IMAGE);
        when(users.selectByIdForUpdate(7L)).thenReturn(new User());
        MockMultipartFile image = new MockMultipartFile("files", "card.png", "image/png", new byte[]{1});
        StoredFile saved = new StoredFile();
        saved.setId(20L);
        when(files.save(7L, FilePurpose.VERIFICATION, image)).thenReturn(saved);
        when(mapper.insert(any(CampusVerification.class))).thenAnswer(invocation -> {
            CampusVerification entity = invocation.getArgument(0);
            entity.setId(1L);
            assertThat(entity.getEvidenceFileId()).isEqualTo(20L);
            assertThat(entity.getEmailEvidence()).isNull();
            return 1;
        });
        assertThat(verification.submitImage(7L, request, List.of(image)).status())
                .isEqualTo(VerificationStatus.PENDING);
        verify(sender, never()).sendCode(any(), any(), any());
    }

    @Test
    void queryExposesBusinessUrlWithoutStorageOrChallengeFields() throws Exception {
        CampusVerification entity = pending();
        when(mapper.selectLatestByUserId(7L)).thenReturn(entity);
        CampusVerification result = verification.getMyLatest(7L);
        assertThat(result.getEvidenceUrl()).isEqualTo("/api/v1/verifications/1/image");
        String json = new ObjectMapper().writeValueAsString(result);
        assertThat(json).doesNotContain("evidenceFileId", "emailEvidence");
    }

    private CreateVerificationRequest emailRequest() {
        CreateVerificationRequest request = new CreateVerificationRequest();
        request.setMethod(VerificationMethod.CAMPUS_EMAIL);
        request.setCampusEmail("student@campus.edu.cn");
        request.setRealName("Student");
        request.setStudentNumber("12345678");
        request.setSchool("Campus");
        return request;
    }

    private CampusVerification pending() {
        CampusVerification entity = new CampusVerification();
        entity.setId(1L);
        entity.setUserId(7L);
        entity.setMethod(VerificationMethod.STUDENT_CARD_IMAGE);
        entity.setStatus(VerificationStatus.PENDING);
        entity.setEvidenceFileId(20L);
        entity.setRealNameCipher("Student");
        entity.setStudentNumberCipher("12345678");
        entity.setSchool("Campus");
        return entity;
    }
}
