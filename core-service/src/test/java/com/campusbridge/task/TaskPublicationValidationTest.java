package com.campusbridge.task;

import com.campusbridge.support.ControllerTestSupport;
import com.campusbridge.task.controller.TaskController;
import com.campusbridge.task.controller.TaskDraftController;
import com.campusbridge.task.dto.request.SaveTaskDraftRequest;
import com.campusbridge.task.service.CompletionService;
import com.campusbridge.task.service.TaskApplicationService;
import com.campusbridge.task.service.TaskDraftService;
import com.campusbridge.task.service.TaskService;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.MediaType;

import static com.campusbridge.support.TestIds.uid;
import static com.campusbridge.support.TestImages.png;
import static org.hamcrest.Matchers.hasItem;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class TaskPublicationValidationTest extends ControllerTestSupport {
    private static final String SUBMISSION = """
            {"category":"ERRAND","campus":"仙林","location":"南门",
             "title":"新标题","description":"新的任务说明","deadline":"2099-01-01T00:00:00","rewardType":"FREE",
             "deliveryDeadline":"2099-01-02T00:00:00",
             "rewardDescription":null,"rewardAmount":null,"completionStandard":"送达",
             "requiresProof":false}
            """;

    private final TaskDraftService drafts = mock(TaskDraftService.class);
    private final TaskService tasks = mock(TaskService.class);

    @BeforeEach
    void setUp() {
        setUpMvc(new TaskController(tasks, mock(CompletionService.class), mock(TaskApplicationService.class)),
                new TaskDraftController(drafts));
    }

    @Test
    void draftUpdateRequiresPositiveVersionButAcceptsIncompleteTerms() throws Exception {
        mvc.perform(put("/task-drafts/" + uid(11)).contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest());
        mvc.perform(put("/task-drafts/" + uid(11)).param("draftVersion", "0")
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(drafts);
        mvc.perform(put("/task-drafts/" + uid(11)).param("draftVersion", "1")
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isOk());
        verify(drafts).update(eq(uid(7)), eq(uid(11)), eq(1), any(SaveTaskDraftRequest.class));
    }

    @Test
    void draftUpdateRejectsOverlongLocation() throws Exception {
        mvc.perform(put("/task-drafts/" + uid(11)).param("draftVersion", "1").contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of("location", "x".repeat(121)))))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors[*].field", hasItem("location")));
        verifyNoInteractions(tasks, drafts);
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "{\"title\":\"草稿\",\"deadline\":\"2000-01-01T00:00:00\"}"})
    void incompleteTaskCanBeSavedAsDraftButCannotBePublished(String body) throws Exception {
        mvc.perform(post("/task-drafts")
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated());
        verify(drafts).create(eq(uid(7)), any(SaveTaskDraftRequest.class));

        mvc.perform(post("/tasks")
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[*].field", hasItem("category")));
        verify(tasks, never()).createTask(any(), any());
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
    @ValueSource(strings = {"{\"campus\":\"未知\"}", "{\"rewardAmount\":10.9}", "{\"rewardType\":1}"})
    void draftRejectsUnknownCampusAndInvalidJsonScalarTypes(String body) throws Exception {
        mvc.perform(post("/task-drafts").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(tasks, drafts);
    }

    @ParameterizedTest
    @ValueSource(strings = {"/tasks", "/task-drafts", "/task-drafts/01950000-0000-7000-8000-000000000001/publish"})
    void taskPublicationRejectsUnsupportedAttachments(String path) throws Exception {
        mvc.perform(multipart(path)
                        .file(png("files", "photo.png")))
                .andExpect(status().isUnsupportedMediaType())
                .andExpect(jsonPath("$.code").value("UNSUPPORTED_MEDIA_TYPE"));
        verifyNoInteractions(tasks, drafts);
    }

    @ParameterizedTest
    @ValueSource(strings = {"category", "campus", "location", "title", "description", "deadline",
            "deliveryDeadline", "rewardType",
            "completionStandard", "requiresProof"})
    void createAndDraftPublicationRequireEveryFormalField(String field) throws Exception {
        var body = (ObjectNode) json.readTree(SUBMISSION);
        body.remove(field);
        for (String path : List.of("/tasks", "/task-drafts/" + uid(1) + "/publish")) {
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
        verify(drafts).create(eq(uid(7)), any(SaveTaskDraftRequest.class));
    }
}
