package com.campusbridge.task;

import com.campusbridge.support.ControllerTestSupport;
import com.campusbridge.task.controller.DisputeController;
import com.campusbridge.task.controller.NegotiationController;
import com.campusbridge.task.controller.TaskApplicationController;
import com.campusbridge.task.controller.TaskController;
import com.campusbridge.task.service.CompletionService;
import com.campusbridge.task.service.DisputeService;
import com.campusbridge.task.service.NegotiationService;
import com.campusbridge.task.service.TaskApplicationService;
import com.campusbridge.task.service.TaskService;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.http.MediaType;

import static com.campusbridge.support.TestIds.uid;
import static org.hamcrest.Matchers.hasItem;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class TaskActionValidationTest extends ControllerTestSupport {
    private final TaskService tasks = mock(TaskService.class);
    private final CompletionService completions = mock(CompletionService.class);
    private final TaskApplicationService applications = mock(TaskApplicationService.class);
    private final DisputeService disputes = mock(DisputeService.class);
    private final NegotiationService negotiations = mock(NegotiationService.class);

    @BeforeEach
    void setUp() {
        setUpMvc(new TaskController(tasks, completions, applications), new TaskApplicationController(applications),
                new DisputeController(disputes), new NegotiationController(negotiations));
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', textBlock = """
            applications       | {"message":"申请接单"}         | termsVersion
            applications       | {"termsVersion":1,"message":" "} | message
            completion         | {}                              | description
            completion/confirm | {}                              | proofId
            completion/confirm | {"proofId":null}                   | proofId
            completion/reject  | {"reason":"补图"}               | proofId
            completion/reject  | {"proofId":"01950000-0000-7000-8000-000000000002","reason":" "}      | reason
            """)
    void applicationsAndCompletionRequireValidFields(String action, String body, String field) throws Exception {
        assertInvalidPost("/tasks/" + uid(1) + "/" + action, body, field);
        verifyNoInteractions(applications, completions, tasks);
    }

    @Test
    void cancellationRejectsMalformedTaskId() throws Exception {
        mvc.perform(post("/tasks/0/cancel"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(tasks);
    }

    @Test
    void disputeEvidenceRejectsBlankTextAndMissingImages() throws Exception {
        String path = "/disputes/" + uid(8) + "/evidence";
        assertInvalidPost(path, "{\"note\":\" \"}", "note");
        mvc.perform(multipart(path + "/images")).andExpect(status().isBadRequest());
        verifyNoInteractions(disputes);
    }

    @Test
    void negotiationReasonsAreValidatedAfterTrimming() throws Exception {
        String path = "/tasks/" + uid(1) + "/negotiations";
        for (String reason : List.of(" ", "字".repeat(301))) {
            mvc.perform(post(path).contentType(MediaType.APPLICATION_JSON)
                            .content(json.writeValueAsString(Map.of("reason", reason))))
                    .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors[*].field", hasItem("reason")));
        }
        mvc.perform(post(path + "/" + uid(3) + "/decision").contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of("action", "REJECT",
                                "rejectionReason", "字".repeat(301)))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[*].field", hasItem("rejectionReason")));
        verifyNoInteractions(negotiations);
        mvc.perform(post(path).contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of("reason", " " + "字".repeat(300)))))
                .andExpect(status().isOk());
    }
}
