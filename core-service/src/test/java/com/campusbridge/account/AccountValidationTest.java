package com.campusbridge.account;

import com.campusbridge.account.controller.AccountController;
import com.campusbridge.account.controller.AuthController;
import com.campusbridge.account.controller.UserController;
import com.campusbridge.account.security.SessionCookie;
import com.campusbridge.account.service.AuthService;
import com.campusbridge.account.service.UserProfileService;
import com.campusbridge.common.web.ApiPaths;
import com.campusbridge.config.SessionProperties;
import com.campusbridge.support.ControllerTestSupport;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.MediaType;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;

import static org.hamcrest.Matchers.hasItem;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class AccountValidationTest extends ControllerTestSupport {
    private final AuthService auth = mock(AuthService.class);
    private final UserProfileService profiles = mock(UserProfileService.class);

    @BeforeEach
    void setUp() {
        setUpMvc(new AuthController(auth, CookieCsrfTokenRepository.withHttpOnlyFalse(),
                        new SessionCookie(new SessionProperties(), new ApiPaths("/api/v1"))),
                new AccountController(auth), new UserController(profiles));
    }

    @ParameterizedTest
    @ValueSource(strings = {"/auth/register", "/auth/login"})
    void authenticationRequiresARequestBody(String path) throws Exception {
        mvc.perform(post(path).contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_REQUEST"));
        verifyNoInteractions(auth);
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', textBlock = """
            /auth/register | {"email":"invalid","password":"Password123","code":"123456"} | email
            /auth/register | {"email":"student@example.test","password":"Password123"}     | code
            /auth/login    | {"email":"student@example.test","password":" "}              | password
            """)
    void invalidCredentialsReturnTheOffendingField(String path, String body, String field) throws Exception {
        assertInvalidPost(path, body, field);
        verifyNoInteractions(auth);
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
    void overlongProfileBioIsRejectedAtTheBoundary() throws Exception {
        mvc.perform(put("/users/me/profile").contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of("nickname", "校园同学", "bio", "x".repeat(501)))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[*].field", hasItem("bio")));
        verifyNoInteractions(profiles);
    }

    @Test
    void profileRejectsUnknownCampus() throws Exception {
        mvc.perform(put("/users/me/profile").contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"nickname":"校园同学","campus":"未知"}
                        """)).andExpect(status().isBadRequest());
        verifyNoInteractions(profiles);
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
}
