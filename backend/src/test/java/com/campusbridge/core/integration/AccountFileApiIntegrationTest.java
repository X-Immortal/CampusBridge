package com.campusbridge.core.integration;

import com.campusbridge.core.common.GlobalExceptionHandler;
import com.campusbridge.core.account.controller.VerificationController;
import com.campusbridge.core.account.entity.CampusVerification;
import com.campusbridge.core.account.entity.User;
import com.campusbridge.core.account.enums.UserRole;
import com.campusbridge.core.account.enums.VerificationMethod;
import com.campusbridge.core.account.enums.VerificationStatus;
import com.campusbridge.core.file.dto.FileContent;
import com.campusbridge.core.file.service.FileService;
import com.campusbridge.core.file.entity.StoredFile;
import com.campusbridge.core.account.mapper.CampusVerificationMapper;
import com.campusbridge.core.account.mapper.UserMapper;
import com.campusbridge.core.account.security.UserPrincipal;
import com.campusbridge.core.account.service.EmailVerificationCodeSender;
import com.campusbridge.core.account.service.impl.VerificationServiceImpl;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.method.annotation.AuthenticationPrincipalArgumentResolver;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class AccountFileApiIntegrationTest {
    private static final String DATA = """
            {"method":"STUDENT_CARD_IMAGE","realName":"Test Student","studentNumber":"test-123",
             "school":"Test Campus"}
            """;
    private CampusVerificationMapper verifications;
    private UserMapper users;
    private FileService files;
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        verifications = mock(CampusVerificationMapper.class);
        users = mock(UserMapper.class);
        files = mock(FileService.class);
        VerificationServiceImpl service = new VerificationServiceImpl(
                verifications, mock(EmailVerificationCodeSender.class), users, files);
        mvc = MockMvcBuilders.standaloneSetup(new VerificationController(service))
                .setCustomArgumentResolvers(new AuthenticationPrincipalArgumentResolver())
                .setControllerAdvice(new GlobalExceptionHandler()).build();
        authenticate(7L, UserRole.USER);
    }

    @Test
    void multipartSubmitsImageAndDataInOneRequest() throws Exception {
        when(users.selectByIdForUpdate(7L)).thenReturn(new User());
        StoredFile file = new StoredFile();
        file.setId(30L);
        when(files.save(any(), any(), any())).thenReturn(file);
        when(verifications.insert(any(CampusVerification.class))).thenAnswer(call -> {
            CampusVerification entity = call.getArgument(0);
            entity.setId(10L);
            return 1;
        });
        mvc.perform(multipart("/api/v1/verifications")
                        .file(new MockMultipartFile("data", "", "application/json", DATA.getBytes()))
                        .file(new MockMultipartFile("files", "card.png", "image/png", new byte[]{1})))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.data.id").value(10))
                .andExpect(jsonPath("$.data.status").value("PENDING"));
    }

    @Test
    void imageJsonAndMissingMultipartFileAreRejected() throws Exception {
        mvc.perform(post("/api/v1/verifications").contentType(MediaType.APPLICATION_JSON).content(DATA))
                .andExpect(status().isBadRequest());
        mvc.perform(multipart("/api/v1/verifications")
                        .file(new MockMultipartFile("data", "", "application/json", DATA.getBytes())))
                .andExpect(status().isBadRequest());
        verify(files, never()).save(any(), any(), any());
    }

    @Test
    void privateImageReadChecksOwnershipAndDisablesCaching() throws Exception {
        CampusVerification entity = new CampusVerification();
        entity.setId(10L);
        entity.setUserId(8L);
        entity.setMethod(VerificationMethod.STUDENT_CARD_IMAGE);
        entity.setStatus(VerificationStatus.PENDING);
        entity.setEvidenceFileId(30L);
        when(verifications.selectById(10L)).thenReturn(entity);
        mvc.perform(get("/api/v1/verifications/10/image")).andExpect(status().isForbidden());
        verify(files, never()).read(any());

        authenticate(8L, UserRole.USER);
        byte[] bytes = {1, 2, 3};
        when(files.read(30L)).thenReturn(new FileContent(new ByteArrayResource(bytes), "image/png", bytes.length));
        mvc.perform(get("/api/v1/verifications/10/image"))
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(content().bytes(bytes));
    }

    @AfterEach
    void clearAuthentication() {
        SecurityContextHolder.clearContext();
    }

    private void authenticate(Long userId, UserRole role) {
        User user = new User();
        user.setId(userId);
        user.setRole(role);
        user.setEnabled(1);
        UserPrincipal principal = new UserPrincipal(user);
        SecurityContextHolder.getContext().setAuthentication(
                UsernamePasswordAuthenticationToken.authenticated(principal, null, principal.getAuthorities()));
    }
}
