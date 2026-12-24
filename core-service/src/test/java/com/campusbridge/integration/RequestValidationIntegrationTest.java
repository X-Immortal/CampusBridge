package com.campusbridge.integration;

import com.campusbridge.account.controller.AccountController;
import com.campusbridge.account.controller.AuthController;
import com.campusbridge.account.controller.UserController;
import com.campusbridge.account.controller.VerificationController;
import com.campusbridge.account.enums.UserRole;
import com.campusbridge.account.security.SessionCookie;
import com.campusbridge.account.security.UserPrincipal;
import com.campusbridge.account.service.AuthService;
import com.campusbridge.account.service.UserProfileService;
import com.campusbridge.account.service.VerificationService;
import com.campusbridge.chat.controller.ConversationController;
import com.campusbridge.chat.dto.request.MessageContext;
import com.campusbridge.chat.dto.request.SendMessageRequest;
import com.campusbridge.chat.enums.MessageContextType;
import com.campusbridge.chat.service.ConversationService;
import com.campusbridge.common.web.ApiPaths;
import com.campusbridge.common.web.GlobalExceptionHandler;
import com.campusbridge.common.web.TraceIdFilter;
import com.campusbridge.community.controller.PostController;
import com.campusbridge.community.dto.request.CreatePostRequest;
import com.campusbridge.community.dto.request.UpdatePostRequest;
import com.campusbridge.community.service.PostService;
import com.campusbridge.community.service.ReplyService;
import com.campusbridge.config.JsonConfig;
import com.campusbridge.config.SessionProperties;
import com.campusbridge.review.controller.ReviewController;
import com.campusbridge.review.service.ReviewService;
import com.campusbridge.task.controller.DisputeController;
import com.campusbridge.task.controller.NegotiationController;
import com.campusbridge.task.controller.TaskApplicationController;
import com.campusbridge.task.controller.TaskController;
import com.campusbridge.task.controller.TaskDraftController;
import com.campusbridge.task.dto.request.SaveTaskDraftRequest;
import com.campusbridge.task.service.CompletionService;
import com.campusbridge.task.service.DisputeService;
import com.campusbridge.task.service.NegotiationService;
import com.campusbridge.task.service.TaskApplicationService;
import com.campusbridge.task.service.TaskDraftService;
import com.campusbridge.task.service.TaskService;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.converter.json.Jackson2ObjectMapperBuilder;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.method.annotation.AuthenticationPrincipalArgumentResolver;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.hamcrest.Matchers.hasItem;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class RequestValidationIntegrationTest {
    private final ObjectMapper json = new ObjectMapper();
    private final TaskDraftService drafts = mock(TaskDraftService.class);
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
    private final NegotiationService negotiations = mock(NegotiationService.class);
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
                        new TaskApplicationController(applications), new NegotiationController(negotiations),
                        new VerificationController(verifications),
                        new AuthController(auth, CookieCsrfTokenRepository.withHttpOnlyFalse(),
                                new SessionCookie(new SessionProperties(), new ApiPaths("/api/v1"))),
                        new AccountController(auth),
                        new TaskController(tasks, completions, applications), new TaskDraftController(drafts),
                        new UserController(profiles))
                .setMessageConverters(new MappingJackson2HttpMessageConverter(jsonBuilder.build()))
                .setCustomArgumentResolvers(new AuthenticationPrincipalArgumentResolver())
                .setControllerAdvice(new GlobalExceptionHandler())
                .addFilters(new TraceIdFilter())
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

    @ParameterizedTest
    @MethodSource("invalidApplications")
    void applicationRejectsMissingVersionOrBlankMessage(String body, String field) throws Exception {
        mvc.perform(post("/tasks/1/applications").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.errors[*].field", hasItem(field)));
        verifyNoInteractions(applications);
    }

    static Stream<Arguments> invalidApplications() {
        return Stream.of(
                Arguments.of("{\"message\":\"申请接单\"}", "termsVersion"),
                Arguments.of("{\"termsVersion\":1,\"message\":\" \"}", "message"));
    }

    @Test
    void draftUpdateAllowsMissingPublicationFieldsButRejectsOverlongValues() throws Exception {
        mvc.perform(put("/task-drafts/11").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest());
        mvc.perform(put("/task-drafts/11").param("draftVersion", "0")
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(drafts);
        mvc.perform(put("/task-drafts/11").param("draftVersion", "1")
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isOk());
        verify(drafts).update(eq(7L), eq(11L), eq(1), any(SaveTaskDraftRequest.class));
        org.mockito.Mockito.clearInvocations(drafts);
        mvc.perform(put("/task-drafts/11").param("draftVersion", "1").contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of("location", "x".repeat(121)))))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(tasks, drafts);
    }

    static Stream<Arguments> invalidPostBodies() {
        return Stream.of(
                Arguments.of("/auth/register", ""),
                Arguments.of("/auth/register",
                        "{\"email\":\"invalid\",\"password\":\"Password123\",\"code\":\"123456\"}"),
                Arguments.of("/auth/register",
                        "{\"email\":\"student@example.test\",\"password\":\"Password123\"}"),
                Arguments.of("/auth/login", ""),
                Arguments.of("/auth/login", "{\"email\":\"student@example.test\",\"password\":\" \"}"),
                Arguments.of("/posts", "{\"title\":\" \",\"content\":\"text\"}"),
                Arguments.of("/tasks/1/completion", "{}"),
                Arguments.of("/tasks/1/completion/confirm", "{}"),
                Arguments.of("/tasks/1/completion/confirm", "{\"proofId\":0}"),
                Arguments.of("/tasks/1/completion/reject", "{\"reason\":\"补图\"}"),
                Arguments.of("/tasks/1/completion/reject", "{\"proofId\":2,\"reason\":\" \"}"),
                Arguments.of("/tasks/1/reviews", "{\"rating\":0}"),
                Arguments.of("/tasks/1/reviews", "{\"rating\":6}")
        );
    }

    @Test
    void postTagsRejectOverLimitAndRequireAListWhenEditing() throws Exception {
        var body = json.createObjectNode().put("title", "标题").put("content", "正文");
        body.putArray("tags").add("一").add("二").add("三").add("四").add("五").add("六");
        mvc.perform(post("/posts").contentType(MediaType.APPLICATION_JSON).content(body.toString()))
                .andExpect(status().isBadRequest());
        body.remove("tags");
        mvc.perform(put("/posts/1").contentType(MediaType.APPLICATION_JSON).content(body.toString()))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(posts);
    }

    @Test
    void postTagsAreValidatedAfterTrimmingBeforeReachingTheService() throws Exception {
        var body = json.createObjectNode().put("title", "标题").put("content", "正文");
        String tag = "字".repeat(19) + "🌷";
        for (String invalid : new String[] {null, "　 ", " " + tag + "字 "}) {
            body.putArray("tags").add(invalid);
            for (var request : List.of(post("/posts"), put("/posts/1"))) {
                mvc.perform(request.contentType(MediaType.APPLICATION_JSON).content(body.toString()))
                        .andExpect(status().isBadRequest())
                        .andExpect(jsonPath("$.errors[*].field", hasItem("tags[0]")));
            }
        }
        verifyNoInteractions(posts);
        body.putArray("tags").add("　" + tag + " ");
        mvc.perform(post("/posts").contentType(MediaType.APPLICATION_JSON).content(body.toString()))
                .andExpect(status().isCreated());
        mvc.perform(put("/posts/1").contentType(MediaType.APPLICATION_JSON).content(body.toString()))
                .andExpect(status().isOk());
        verify(posts).createPost(7L, new CreatePostRequest("标题", "正文", List.of(tag)));
        verify(posts).updatePost(7L, 1L, new UpdatePostRequest("标题", "正文", List.of(tag), null));
    }

    @Test
    void overlongProfileBioIsRejectedAtTheBoundary() throws Exception {
        mvc.perform(put("/users/me/profile").contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of("nickname", "校园同学", "bio", "x".repeat(501)))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[*].field", hasItem("bio")));
        verifyNoInteractions(profiles);
    }

    @Test
    void cancellationRejectsNonPositiveTaskId() throws Exception {
        mvc.perform(post("/tasks/0/cancel"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(tasks);
    }

    @Test
    void cancellationWithoutRequestBodyReachesService() throws Exception {
        mvc.perform(post("/tasks/1/cancel"))
                .andExpect(status().isNoContent());
        verify(tasks).cancelTask(7L, 1L);
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "{}",
            "{\"realName\":\"Student\",\"studentNumber\":\"123\",\"school\":\"Campus\"}"
    })
    void verificationValidationPreservesItsErrorCode(String body) throws Exception {
        mvc.perform(multipart("/verifications").file(new org.springframework.mock.web.MockMultipartFile(
                        "data", "", "application/json", body.getBytes(java.nio.charset.StandardCharsets.UTF_8))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
        verifyNoInteractions(verifications);
    }

    @Test
    void verificationCancellationRequiresAPositiveId() throws Exception {
        mvc.perform(delete("/verifications/current")).andExpect(status().isBadRequest());
        mvc.perform(delete("/verifications/current").param("verificationId", "0"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(verifications);
    }

    @ParameterizedTest
    @ValueSource(strings = {"title", "content"})
    void postUpdateRequiresBothTitleAndContent(String field) throws Exception {
        var body = json.createObjectNode().put("title", "标题").put("content", "正文");
        body.putArray("tags");
        body.remove(field);
        mvc.perform(put("/posts/1").contentType(MediaType.APPLICATION_JSON).content(body.toString()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[*].field", hasItem(field)));
        verifyNoInteractions(posts);
    }

    @Test
    void completePostUpdateReachesService() throws Exception {
        mvc.perform(put("/posts/1").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Updated title\",\"content\":\"Updated content\",\"tags\":[]}"))
                .andExpect(status().isOk());
        verify(posts).updatePost(eq(7L), eq(1L), any(UpdatePostRequest.class));
    }

    @Test
    void postStateActionsUseDedicatedEndpoints() throws Exception {
        mvc.perform(post("/posts/1/close")).andExpect(status().isOk());
        mvc.perform(post("/posts/1/reopen")).andExpect(status().isOk());
        verify(posts).closePost(7L, 1L);
        verify(posts).reopenPost(7L, 1L);
    }

    @Test
    void textAndImageMessagesBindOnlyTheirOwnPayloads() throws Exception {
        String path = "/conversations/8/messages";
        var context = new MessageContext(MessageContextType.POST, 2L);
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

    @ParameterizedTest
    @ValueSource(strings = {"/posts", "/posts/1", "/tasks/1/completion", "/tasks/1/disputes",
            "/disputes/1/evidence/images"})
    void tenImagesAreRejectedBeforeCallingTheService(String path) throws Exception {
        var request = multipart(path.equals("/posts/1") ? HttpMethod.PUT : HttpMethod.POST, path);
        var body = switch (path) {
            case "/posts", "/posts/1" -> "{\"title\":\"求助\",\"content\":\"课程资料\",\"tags\":[]}";
            case "/tasks/1/completion" -> "{\"description\":\"已交付\"}";
            case "/tasks/1/disputes" -> "{\"reason\":\"缺少材料\"}";
            default -> null;
        };
        if (body != null) {
            request.file(new MockMultipartFile("data", "", "application/json",
                    body.getBytes(java.nio.charset.StandardCharsets.UTF_8)));
        }
        for (int i = 0; i < 10; i++) {
            request.file(new MockMultipartFile("files", i + ".png", "image/png", new byte[]{1}));
        }
        mvc.perform(request).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[*].field", hasItem("files")));
        verifyNoInteractions(posts, completions, disputes);
    }

    @Test
    void unknownCampusCannotBeSavedToAProfileOrDraft() throws Exception {
        mvc.perform(put("/users/me/profile").contentType(MediaType.APPLICATION_JSON)
                .content("{\"nickname\":\"校园同学\",\"campus\":\"未知\"}")).andExpect(status().isBadRequest());
        mvc.perform(post("/task-drafts").contentType(MediaType.APPLICATION_JSON)
                .content("{\"campus\":\"未知\"}")).andExpect(status().isBadRequest());
        verifyNoInteractions(profiles, drafts);
    }

    @Test
    void disputeEvidenceUsesTextOrAtLeastOneImage() throws Exception {
        String path = "/disputes/8/evidence";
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

    @ParameterizedTest
    @ValueSource(strings = {"/auth/register", "/auth/register/confirm", "/users/me/profile"})
    void nicknameLengthCountsUnicodeCodePoints(String path) throws Exception {
        boolean profile = path.equals("/users/me/profile");
        var body = json.createObjectNode();
        if (!profile) {
            body.put("email", "student@example.test").put("password", "passwordTest1");
            if (path.endsWith("/confirm")) {
                body.put("registrationToken", "a".repeat(43));
            } else {
                body.put("code", "123456");
            }
        }
        String name = "江".repeat(19) + "🌷";
        body.put("nickname", name + "字");
        mvc.perform((profile ? put(path) : post(path)).contentType(MediaType.APPLICATION_JSON).content(body.toString()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[*].field", hasItem("nickname")));
        verifyNoInteractions(auth, profiles);
        body.put("nickname", name);
        mvc.perform((profile ? put(path) : post(path)).contentType(MediaType.APPLICATION_JSON).content(body.toString()))
                .andExpect(profile ? status().isOk() : status().isCreated());
    }

    @Test
    void invalidRegistrationReturnsFieldDetailsBeforeCallingService() throws Exception {
        mvc.perform(post("/auth/register")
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
        mvc.perform(post("/task-drafts")
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated());
        verify(drafts).create(eq(7L), any(SaveTaskDraftRequest.class));

        mvc.perform(post("/tasks")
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
        mvc.perform(post("/task-drafts")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body.formatted("x".repeat(101))))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(tasks, drafts);
    }

    @ParameterizedTest
    @ValueSource(strings = {"{\"rewardAmount\":10.9}", "{\"rewardType\":1}"})
    void draftRejectsInvalidJsonScalarTypes(String body) throws Exception {
        mvc.perform(post("/task-drafts").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(tasks, drafts);
    }

    @Test
    void reviewRejectsFractionalRating() throws Exception {
        mvc.perform(post("/tasks/1/reviews").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"rating\":4.8}"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(reviews);
    }

    @ParameterizedTest
    @ValueSource(strings = {"/tasks", "/task-drafts", "/task-drafts/1/publish"})
    void taskPublicationRejectsUnsupportedAttachments(String path) throws Exception {
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart(path)
                        .file(new org.springframework.mock.web.MockMultipartFile(
                                "files", "photo.png", "image/png", new byte[]{1})))
                .andExpect(status().isUnsupportedMediaType())
                .andExpect(jsonPath("$.code").value("UNSUPPORTED_MEDIA_TYPE"));
        verifyNoInteractions(tasks, drafts);
    }

    @ParameterizedTest
    @ValueSource(strings = {"category", "campus", "location", "title", "description", "deadline",
            "deliveryDeadline", "rewardType",
            "completionStandard", "requiresProof"})
    void createAndDraftPublicationRequireEveryFormalField(String field) throws Exception {
        var body = (ObjectNode) json.readTree(submissionBody("2099-01-01T00:00:00"));
        body.remove(field);
        for (String path : List.of("/tasks", "/task-drafts/1/publish")) {
            var request = post(path);
            if (path.endsWith("/publish")) {
                request.param("draftVersion", "1");
            }
            mvc.perform(request.contentType(MediaType.APPLICATION_JSON).content(body.toString()))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.errors[*].field", hasItem(field)));
        }
        verifyNoInteractions(tasks, drafts);
    }

    @ParameterizedTest
    @ValueSource(strings = {"{\"rewardType\":\"ONLINE\"}", "{\"rewardType\":\"FREE\",\"rewardAmount\":2}",
            "{\"rewardType\":\"OFFLINE\",\"rewardDescription\":\" \"}",
            "{\"rewardType\":\"OFFLINE\",\"rewardAmount\":1}"})
    void draftsAcceptIncompleteRewardFields(String reward) throws Exception {
        mvc.perform(post("/task-drafts").contentType(MediaType.APPLICATION_JSON).content(reward))
                .andExpect(status().isCreated());
        verify(drafts).create(eq(7L), any(SaveTaskDraftRequest.class));
    }

    @Test
    void negotiationReasonsAreValidatedAfterTrimming() throws Exception {
        String path = "/tasks/1/negotiations";
        for (String reason : List.of(" ", "字".repeat(301))) {
            mvc.perform(post(path).contentType(MediaType.APPLICATION_JSON)
                            .content(json.writeValueAsString(Map.of("reason", reason))))
                    .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors[*].field", hasItem("reason")));
        }
        mvc.perform(post(path + "/3/decision").contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of("action", "REJECT",
                                "rejectionReason", "字".repeat(301)))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[*].field", hasItem("rejectionReason")));
        verifyNoInteractions(negotiations);
        mvc.perform(post(path).contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of("reason", " " + "字".repeat(300)))))
                .andExpect(status().isOk());
    }

    private String submissionBody(String deadline) {
        return """
                {"category":"ERRAND","campus":"仙林","location":"南门",
                 "title":"新标题","description":"新的任务说明","deadline":"%s","rewardType":"FREE",
                 "deliveryDeadline":"2099-01-02T00:00:00",
                 "rewardDescription":null,"rewardAmount":null,"completionStandard":"送达",
                 "requiresProof":false}
                """.formatted(deadline);
    }

    @ParameterizedTest
    @ValueSource(strings = {"interestTags", "skillTags"})
    void profileRejectsNullTagElements(String field) throws Exception {
        mvc.perform(put("/users/me/profile").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nickname":"校园同学","%s":["数学",null]}
                                """.formatted(field)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[*].field", hasItem(field + "[1]")));
        verifyNoInteractions(profiles);
    }

    @Test
    void profileChecksTagElementLength() throws Exception {
        mvc.perform(put("/users/me/profile")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of(
                                "nickname", "校园同学", "interestTags", List.of("x".repeat(31))))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[*].field", hasItem("interestTags[0]")));
        verifyNoInteractions(profiles);
    }

    @ParameterizedTest
    @ValueSource(strings = {"a1short", "12345678", "abcdefgh", "Pass 123", "Pass123中", "Pass123\n",
            "Pass1234Pass1234Pass1234Pass1234!"})
    void invalidNewPasswordIsRejectedBeforeAccountService(String password) throws Exception {
        mvc.perform(put("/account/password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of("oldPassword", "before123", "newPassword", password))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[*].field", hasItem("newPassword")));
        verifyNoInteractions(auth);
    }

    @ParameterizedTest
    @ValueSource(strings = {" ", "　", "\t\n"})
    void whitespaceOnlyCredentialsAreRejected(String email) throws Exception {
        mvc.perform(post("/auth/login")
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
