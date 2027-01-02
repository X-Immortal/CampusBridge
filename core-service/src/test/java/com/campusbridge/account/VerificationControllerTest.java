package com.campusbridge.account;

import com.campusbridge.account.controller.VerificationController;
import com.campusbridge.account.entity.CampusVerification;
import com.campusbridge.account.entity.User;
import com.campusbridge.account.enums.VerificationStatus;
import com.campusbridge.account.mapper.CampusVerificationMapper;
import com.campusbridge.account.mapper.UserMapper;
import com.campusbridge.account.security.IdentityCipher;
import com.campusbridge.account.service.VerificationService;
import com.campusbridge.account.service.impl.VerificationServiceImpl;
import com.campusbridge.common.web.ApiPaths;
import com.campusbridge.file.dto.view.FileContent;
import com.campusbridge.file.entity.StoredFile;
import com.campusbridge.file.service.FileService;
import com.campusbridge.support.ControllerTestSupport;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.mock.web.MockMultipartFile;

import static com.campusbridge.support.TestIds.uid;
import static com.campusbridge.support.TestImages.png;
import static org.hamcrest.Matchers.hasItem;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class VerificationControllerTest extends ControllerTestSupport {
    private static final String DATA = """
            {"realName":"Test Student","studentNumber":"12345678","school":"Test Campus"}
            """;
    private final CampusVerificationMapper verifications = mock(CampusVerificationMapper.class);
    private final UserMapper users = mock(UserMapper.class);
    private final FileService files = mock(FileService.class);
    private final VerificationService service = spy(new VerificationServiceImpl(
            verifications, users, files, new IdentityCipher("test-only"),
            mock(ApplicationEventPublisher.class), new ApiPaths("/api/v1")));

    @BeforeEach
    void setUp() {
        setUpMvc(new VerificationController(service));
    }

    private MockMultipartFile data(String body) {
        return new MockMultipartFile("data", "", "application/json", body.getBytes(StandardCharsets.UTF_8));
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", """
            {"realName":"Student","studentNumber":"123","school":"Campus"}
            """})
    void verificationValidationPreservesItsErrorCode(String body) throws Exception {
        mvc.perform(multipart("/verifications").file(data(body)).file(png("file", "card.png")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.errors[*].field", hasItem("studentNumber")))
                .andExpect(jsonPath("$.data").doesNotExist())
                .andExpect(jsonPath("$.meta.requestId").isNotEmpty());
        verifyNoInteractions(service);
    }

    @Test
    void verificationCancellationRequiresAPositiveId() throws Exception {
        mvc.perform(delete("/verifications/current")).andExpect(status().isBadRequest());
        mvc.perform(delete("/verifications/current").param("verificationId", "0"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }

    @Test
    void multipartSubmitsImageAndDataInOneRequest() throws Exception {
        when(users.selectByIdForUpdate(uid(7))).thenReturn(new User());
        StoredFile file = new StoredFile();
        file.setId(uid(30));
        when(files.save(any(), any(), any())).thenReturn(file);
        when(verifications.insert(any(CampusVerification.class))).thenAnswer(call -> {
            CampusVerification entity = call.getArgument(0);
            entity.setId(uid(10));
            return 1;
        });
        mvc.perform(multipart("/verifications").file(data(DATA)).file(png("file", "card.png")))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.data.id").value(uid(10).toString()))
                .andExpect(jsonPath("$.data.status").value("PENDING"));
    }

    @Test
    void imageJsonAndMissingMultipartFileAreRejected() throws Exception {
        mvc.perform(post("/verifications")
                        .contentType("application/json").content(DATA))
                .andExpect(status().isUnsupportedMediaType())
                .andExpect(jsonPath("$.code").value("UNSUPPORTED_MEDIA_TYPE"));
        mvc.perform(multipart("/verifications").file(data(DATA)))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(service, files);
    }

    @Test
    void privateImageReadChecksOwnershipAndDisablesCaching() throws Exception {
        CampusVerification entity = new CampusVerification();
        entity.setId(uid(10));
        entity.setUserId(uid(8));
        entity.setStatus(VerificationStatus.PENDING);
        entity.setEvidenceFileId(uid(30));
        when(verifications.selectById(uid(10))).thenReturn(entity);
        mvc.perform(get("/verifications/" + uid(10) + "/image")).andExpect(status().isForbidden());
        verify(files, never()).read(any());

        asVerified(uid(8));
        byte[] bytes = {1, 2, 3};
        when(files.read(uid(30))).thenReturn(new FileContent(new ByteArrayResource(bytes), "image/png", bytes.length));
        mvc.perform(get("/verifications/" + uid(10) + "/image"))
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(content().contentType("image/png"))
                .andExpect(content().bytes(bytes));
    }

    @Test
    void repeatedVerificationReturnsConflict() throws Exception {
        CampusVerification existing = new CampusVerification();
        existing.setStatus(VerificationStatus.VERIFIED);
        when(verifications.selectLatestByUserId(uid(7))).thenReturn(existing);
        when(users.selectByIdForUpdate(uid(7))).thenReturn(new User());
        mvc.perform(multipart("/verifications").file(data(DATA)).file(png("file", "card.png")))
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
        when(verifications.selectLatestByUserId(uid(7)))
                .thenThrow(new DataAccessResourceFailureException("database down"));
        mvc.perform(get("/verifications"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.code").value("INTERNAL_ERROR"));
    }
}
