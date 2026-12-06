package com.campusbridge.core.integration;

import com.campusbridge.core.account.enums.UserRole;
import com.campusbridge.core.account.security.UserPrincipal;
import org.junit.jupiter.api.AfterEach;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.method.annotation.AuthenticationPrincipalArgumentResolver;

import com.campusbridge.core.common.GlobalExceptionHandler;
import com.campusbridge.core.account.controller.AccountController;
import com.campusbridge.config.SessionProperties;
import com.campusbridge.config.JsonConfig;
import com.campusbridge.core.chat.controller.ConversationController;
import com.campusbridge.core.chat.dto.request.MessageContext;
import com.campusbridge.core.chat.dto.request.SendMessageRequest;
import com.campusbridge.core.chat.service.ConversationService;
import com.campusbridge.core.common.enums.ContentItemType;
import com.campusbridge.core.task.controller.DisputeController;
import com.campusbridge.core.task.service.DisputeService;
import com.campusbridge.core.account.controller.AuthController;
import com.campusbridge.core.account.security.SessionCookie;
import com.campusbridge.core.community.controller.PostController;
import com.campusbridge.core.review.controller.ReviewController;
import com.campusbridge.core.task.controller.TaskApplicationController;
import com.campusbridge.core.task.controller.TaskController;
import com.campusbridge.core.account.controller.UserController;
import com.campusbridge.core.account.controller.VerificationController;
import com.campusbridge.core.task.dto.request.ResendTaskRequest;
import com.campusbridge.core.task.dto.request.SaveTaskDraftRequest;
import com.campusbridge.core.community.dto.request.UpdatePostRequest;
import com.campusbridge.core.task.dto.request.UpdateTaskRequest;
import com.campusbridge.core.account.service.AuthService;
import com.campusbridge.core.task.service.CompletionService;
import com.campusbridge.core.community.service.PostService;
import com.campusbridge.core.community.service.ReplyService;
import com.campusbridge.core.review.service.ReviewService;
import com.campusbridge.core.task.service.TaskApplicationService;
import com.campusbridge.core.task.service.TaskDetailService;
import com.campusbridge.core.task.service.TaskService;
import com.campusbridge.core.account.service.UserProfileService;
import com.campusbridge.core.account.service.VerificationService;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.MediaType;
import org.springframework.http.converter.json.Jackson2ObjectMapperBuilder;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import static org.hamcrest.Matchers.hasItem;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class RequestValidationIntegrationTest {
    private final ObjectMapper json = new ObjectMapper();
    private final TaskService tasks = mock(TaskService.class);
    private final AuthService auth = mock(AuthService.class);
    private final UserProfileService profiles = mock(UserProfileService.class);
    private final PostService posts = mock(PostService.class);
    private final ReviewService reviews = mock(ReviewService.class);
    private final TaskApplicationService applications = mock(TaskApplicationService.class);
    private final VerificationService verifications = mock(VerificationService.class);
    private final CompletionService completions = mock(CompletionService.class);
    private final ConversationService conversations = mock(ConversationService.class);
    private final DisputeService disputes = mock(DisputeService.class);
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        authenticate(7L);
        var jsonBuilder = Jackson2ObjectMapperBuilder.json();
        new JsonConfig().strictScalarTypes().customize(jsonBuilder);
        mvc = MockMvcBuilders.standaloneSetup(
                        new PostController(posts, mock(ReplyService.class)),
                        new ConversationController(conversations), new DisputeController(disputes),
                        new ReviewController(reviews),
                        new TaskApplicationController(applications),
                        new VerificationController(verifications),
                        new AuthController(auth, CookieCsrfTokenRepository.withHttpOnlyFalse(),
                                new SessionCookie(new SessionProperties())),
                        new AccountController(auth),
                        new TaskController(tasks,
                                mock(TaskDetailService.class), completions, applications),
                        new UserController(profiles))
                .setMessageConverters(new MappingJackson2HttpMessageConverter(jsonBuilder.build()))
                .setCustomArgumentResolvers(new AuthenticationPrincipalArgumentResolver())
                .setControllerAdvice(new GlobalExceptionHandler())
                .addFilters(new com.campusbridge.filter.TraceIdFilter())
                .build();
    }

    @ParameterizedTest
    @MethodSource("invalidPostBodies")
    void invalidBodyNeverReachesBusinessService(String path, String body) throws Exception {
        mvc.perform(post(path).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(body.isEmpty() ? "INVALID_REQUEST" : "VALIDATION_FAILED"));
        verifyNoInteractions(auth, posts, applications, completions, reviews, tasks);
    }

    @Test
    void draftUpdateAllowsMissingPublicationFieldsButRejectsOverlongValues() throws Exception {
        mvc.perform(put("/api/v1/tasks/11/draft").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isOk());
        verify(tasks).updateDraft(eq(7L), eq(11L), any(SaveTaskDraftRequest.class));
        org.mockito.Mockito.clearInvocations(tasks);
        mvc.perform(put("/api/v1/tasks/11/draft").contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of("location", "x".repeat(121)))))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(tasks);
    }

    static Stream<Arguments> invalidPostBodies() {
        return Stream.of(
                Arguments.of("/api/v1/auth/register", ""),
                Arguments.of("/api/v1/auth/register",
                        "{\"email\":\"invalid\",\"password\":\"Password123\",\"code\":\"123456\"}"),
                Arguments.of("/api/v1/auth/register",
                        "{\"email\":\"student@example.test\",\"password\":\"Password123\"}"),
                Arguments.of("/api/v1/auth/login", ""),
                Arguments.of("/api/v1/auth/login", "{\"email\":\"student@example.test\",\"password\":\" \"}"),
                Arguments.of("/api/v1/posts", "{\"category\":\"INQUIRY_HELP\",\"title\":\" \",\"content\":\"text\"}"),
                Arguments.of("/api/v1/tasks/1/applications", "{\"message\":\" \"}"),
                Arguments.of("/api/v1/tasks/1/completion", "{}"),
                Arguments.of("/api/v1/tasks/1/completion/reject", "{\"reason\":\" \"}"),
                Arguments.of("/api/v1/tasks/1/reviews", "{\"rating\":0}"),
                Arguments.of("/api/v1/tasks/1/reviews", "{\"rating\":6}")
        );
    }

    @Test
    void overlongProfileBioIsRejectedAtTheBoundary() throws Exception {
        mvc.perform(put("/api/v1/users/me/profile").contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of("bio", "x".repeat(501)))))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(profiles);
    }

    @Test
    void cancellationReasonUsesRequestBodyValidation() throws Exception {
        mvc.perform(post("/api/v1/tasks/1/cancel").contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of("reason", "x".repeat(301)))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.errors[*].field", hasItem("reason")));
        verifyNoInteractions(tasks);
    }

    @Test
    void cancellationAllowsOmittedReasonForServiceToCheckTaskState() throws Exception {
        mvc.perform(post("/api/v1/tasks/1/cancel"))
                .andExpect(status().isNoContent());
        verify(tasks).cancelTask(7L, 1L, null);
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "{}",
            "{\"realName\":\"Student\",\"studentNumber\":\"123\",\"school\":\"Campus\"}"
    })
    void verificationValidationPreservesItsErrorCode(String body) throws Exception {
        mvc.perform(multipart("/api/v1/verifications").file(new org.springframework.mock.web.MockMultipartFile(
                        "data", "", "application/json", body.getBytes(java.nio.charset.StandardCharsets.UTF_8))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
        verifyNoInteractions(verifications);
    }

    @Test
    void postUpdateRequiresBothTitleAndContent() throws Exception {
        mvc.perform(put("/api/v1/posts/1")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"title\":\"Updated title\"}"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(posts);
    }

    @Test
    void completePostUpdateReachesService() throws Exception {
        mvc.perform(put("/api/v1/posts/1").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Updated title\",\"content\":\"Updated content\"}"))
                .andExpect(status().isOk());
        verify(posts).updatePost(eq(7L), eq(1L), any(UpdatePostRequest.class));
    }

    @Test
    void postStateActionsUseDedicatedEndpoints() throws Exception {
        mvc.perform(post("/api/v1/posts/1/close")).andExpect(status().isOk());
        mvc.perform(post("/api/v1/posts/1/reopen")).andExpect(status().isOk());
        verify(posts).closePost(7L, 1L);
        verify(posts).reopenPost(7L, 1L);
    }

    @Test
    void textAndImageMessagesBindOnlyTheirOwnPayloads() throws Exception {
        String path = "/api/v1/conversations/8/messages";
        var context = new MessageContext(ContentItemType.POST, 2L);
        mvc.perform(post(path).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"content":"约在校门口","context":{"type":"POST","id":2}}
                                """))
                .andExpect(status().isCreated());
        var image = new MockMultipartFile("file", "fixture.png", "image/png", new byte[]{1});
        var part = new MockMultipartFile("context", "", "application/json", json.writeValueAsBytes(context));
        mvc.perform(multipart(path + "/image").file(image).file(part)).andExpect(status().isCreated());
        mvc.perform(multipart(path).file(image)).andExpect(status().isUnsupportedMediaType());
        verify(conversations).sendMessage(7L, 8L, new SendMessageRequest("约在校门口", context));
        verify(conversations).sendImageMessage(7L, 8L, image, context);
    }

    @Test
    void disputeEvidenceUsesTextOrAtLeastOneImage() throws Exception {
        String path = "/api/v1/disputes/8/evidence";
        mvc.perform(post(path).contentType(MediaType.APPLICATION_JSON).content("{\"note\":\" \"}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors[*].field", hasItem("note")));
        mvc.perform(post(path).contentType(MediaType.APPLICATION_JSON).content("{\"note\":\"已补提交付说明\"}"))
                .andExpect(status().isOk());
        mvc.perform(multipart(path + "/images")).andExpect(status().isBadRequest());
        var image = new MockMultipartFile("files", "fixture.png", "image/png", new byte[]{1});
        mvc.perform(multipart(path + "/images").file(image)).andExpect(status().isOk());
        verify(disputes).supplement(7L, 8L, "已补提交付说明", List.of());
        verify(disputes).supplement(7L, 8L, null, List.of(image));
    }

    @Test
    void invalidRegistrationReturnsFieldDetailsBeforeCallingService() throws Exception {
        mvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.errors[*].field", hasItem("code")))
                .andExpect(jsonPath("$.meta.requestId").isNotEmpty())
                .andExpect(jsonPath("$.data").doesNotExist());
        verifyNoInteractions(auth);
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "{\"title\":\"草稿\",\"deadline\":\"2000-01-01T00:00:00\"}"})
    void incompleteTaskCanBeSavedAsDraftButCannotBePublished(String body) throws Exception {
        mvc.perform(post("/api/v1/tasks/drafts")
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated());
        verify(tasks).saveDraft(eq(7L), any(SaveTaskDraftRequest.class));

        mvc.perform(post("/api/v1/tasks")
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[*].field", hasItem("category")));
        verify(tasks, org.mockito.Mockito.never()).createTask(any(), any());
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "{\"rewardAmount\":0}",
            "{\"title\":\"%s\"}"
    })
    void draftStillEnforcesFieldLimits(String body) throws Exception {
        mvc.perform(post("/api/v1/tasks/drafts")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body.formatted("x".repeat(101))))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(tasks);
    }

    @ParameterizedTest
    @ValueSource(strings = {"{\"rewardAmount\":10.9}", "{\"rewardType\":1}"})
    void draftRejectsInvalidJsonScalarTypes(String body) throws Exception {
        mvc.perform(post("/api/v1/tasks/drafts").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(tasks);
    }

    @Test
    void reviewRejectsFractionalRating() throws Exception {
        mvc.perform(post("/api/v1/tasks/1/reviews").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"rating\":4.8}"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(reviews);
    }

    @Test
    void resendRequiresJsonWithDeadline() throws Exception {
        mvc.perform(post("/api/v1/tasks/1/resend").contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/api/v1/tasks/1/resend").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[*].field", hasItem("deadline")));
        verifyNoInteractions(tasks);
    }

    @Test
    void repostPassesOnlyTheNewDeadlineToTheService() throws Exception {
        mvc.perform(post("/api/v1/tasks/1/resend").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"deadline\":\"2099-01-01T00:00:00\"}"))
                .andExpect(status().isOk());
        verify(tasks).resendTask(7L, 1L, new ResendTaskRequest(java.time.LocalDateTime.of(2099, 1, 1, 0, 0)));
    }

    @ParameterizedTest
    @ValueSource(strings = {"/api/v1/tasks", "/api/v1/tasks/drafts", "/api/v1/tasks/1/resend"})
    void taskPublicationRejectsUnsupportedAttachments(String path) throws Exception {
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart(path)
                        .file(new org.springframework.mock.web.MockMultipartFile(
                                "files", "photo.png", "image/png", new byte[]{1})))
                .andExpect(status().isUnsupportedMediaType())
                .andExpect(jsonPath("$.code").value("UNSUPPORTED_MEDIA_TYPE"));
        verifyNoInteractions(tasks);
    }

    @Test
    void repostRejectsExpiredDeadline() throws Exception {
        String body = "{\"deadline\":\"2000-01-01T00:00:00\"}";
        mvc.perform(post("/api/v1/tasks/1/resend")
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[*].field", hasItem("deadline")));
        verifyNoInteractions(tasks);
    }

    @ParameterizedTest
    @ValueSource(strings = {"category", "campus", "location", "title", "description", "deadline", "rewardType",
            "completionStandard", "requiresProof"})
    void createAndDraftPublicationRequireEveryFormalField(String field) throws Exception {
        var body = (ObjectNode) json.readTree(submissionBody("2099-01-01T00:00:00"));
        body.remove(field);
        for (String path : List.of("/api/v1/tasks", "/api/v1/tasks/1/publish")) {
            mvc.perform(post(path).contentType(MediaType.APPLICATION_JSON).content(body.toString()))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.errors[*].field", hasItem(field)));
        }
        verifyNoInteractions(tasks);
    }

    @ParameterizedTest
    @ValueSource(strings = {"{\"rewardType\":\"POINTS\"}", "{\"rewardType\":\"FREE\",\"rewardAmount\":2}",
            "{\"rewardType\":\"OFFLINE\",\"rewardDescription\":\" \"}",
            "{\"rewardType\":\"OFFLINE\",\"rewardAmount\":1}"})
    void draftsAcceptIncompleteRewardFields(String reward) throws Exception {
        mvc.perform(post("/api/v1/tasks/drafts").contentType(MediaType.APPLICATION_JSON).content(reward))
                .andExpect(status().isCreated());
        verify(tasks).saveDraft(eq(7L), any(SaveTaskDraftRequest.class));
    }

    @Test
    void taskUpdateRequiresCompleteEditableFields() throws Exception {
        mvc.perform(put("/api/v1/tasks/1")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"title\":\"新标题\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[*].field", hasItem("deadline")));
        verifyNoInteractions(tasks);
    }

    @Test
    void completeTaskUpdateAcceptsClearedOptionalValues() throws Exception {
        mvc.perform(put("/api/v1/tasks/1")
                        .contentType(MediaType.APPLICATION_JSON).content(updateBody("2099-01-01T00:00:00")))
                .andExpect(status().isOk());
        verify(tasks).updateTask(eq(7L), eq(1L), any(UpdateTaskRequest.class));
    }

    @Test
    void completeTaskUpdateRejectsPastDeadline() throws Exception {
        mvc.perform(put("/api/v1/tasks/1")
                        .contentType(MediaType.APPLICATION_JSON).content(updateBody("2000-01-01T00:00:00")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[*].field", hasItem("deadline")));
        verifyNoInteractions(tasks);
    }

    private String updateBody(String deadline) throws Exception {
        var body = (ObjectNode) json.readTree(submissionBody(deadline));
        body.remove(List.of("category", "rewardType", "rewardAmount"));
        return body.toString();
    }

    private String submissionBody(String deadline) {
        return """
                {"category":"ERRAND","campus":"仙林","location":"南门",
                 "title":"新标题","description":"新的任务说明","deadline":"%s","rewardType":"FREE",
                 "rewardDescription":null,"rewardAmount":null,"completionStandard":"送达",
                 "requiresProof":false}
                """.formatted(deadline);
    }

    @Test
    void profileChecksTagElementLength() throws Exception {
        mvc.perform(put("/api/v1/users/me/profile")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of("interestTags", List.of("x".repeat(31))))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[*].field", hasItem("interestTags[0]")));
        verifyNoInteractions(profiles);
    }

    @Test
    void shortPasswordIsRejectedBeforeAccountService() throws Exception {
        mvc.perform(put("/api/v1/account/password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"oldPassword\":\"before123\",\"newPassword\":\"12345\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[*].field", hasItem("newPassword")));
        verifyNoInteractions(auth);
    }

    @ParameterizedTest
    @ValueSource(strings = {" ", "　", "\t\n"})
    void whitespaceOnlyCredentialsAreRejected(String email) throws Exception {
        mvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of("email", email, "password", "pass123"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[*].field", hasItem("email")));
        verifyNoInteractions(auth);
    }
    private void authenticate(Long userId) {
        UserPrincipal principal = new UserPrincipal(userId, null, UserRole.USER, true);
        SecurityContextHolder.getContext().setAuthentication(
                UsernamePasswordAuthenticationToken.authenticated(principal, null, principal.getAuthorities()));
    }

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

}
