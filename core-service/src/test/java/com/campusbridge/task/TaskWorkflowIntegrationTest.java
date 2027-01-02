package com.campusbridge.task;

import com.campusbridge.account.enums.UserRole;
import com.campusbridge.account.security.JwtTokenIssuer;
import com.campusbridge.task.entity.Task;
import com.campusbridge.task.entity.TaskDispute;
import com.campusbridge.task.entity.TaskDraft;
import com.campusbridge.task.enums.TaskStatus;
import com.campusbridge.task.mapper.TaskDraftMapper;
import com.campusbridge.task.service.DisputeService;
import com.campusbridge.task.service.TaskApplicationService;
import com.campusbridge.task.service.TaskService;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static com.campusbridge.support.TestCaller.SESSION;
import static com.campusbridge.support.TestIds.uid;
import static com.campusbridge.support.TestImages.png;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class TaskWorkflowIntegrationTest {
    @Autowired private MockMvc mvc;
    @Autowired private JwtTokenIssuer tokens;
    @MockitoBean private TaskDraftMapper drafts;
    @MockitoBean private TaskApplicationService matching;
    @MockitoBean private TaskService tasks;
    @MockitoBean private DisputeService disputes;
    private String bearer;

    @BeforeEach
    void session() {
        bearer = "Bearer " + tokens.issueAccessToken(uid(51), UserRole.USER, true, SESSION);
    }

    @Test
    void directAcceptanceRequiresTheVersionAndReturnsTheTask() throws Exception {
        var row = new Task();
        row.setId(uid(25));
        row.setStatus(TaskStatus.IN_PROGRESS);
        when(matching.acceptDirect(uid(51), uid(25), 1)).thenReturn(com.campusbridge.task.dto.view.TaskView.from(row));
        mvc.perform(post("/tasks/" + uid(25) + "/accept")).andExpect(status().isUnauthorized());
        mvc.perform(post("/tasks/" + uid(25) + "/accept").header("Authorization", bearer))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/tasks/" + uid(25) + "/accept").header("Authorization", bearer)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"termsVersion\":1}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.id").value(uid(25).toString()))
                .andExpect(jsonPath("$.data.status").value("IN_PROGRESS"));
    }

    @Test
    void draftAndFormalPublishUseDifferentValidationRules() throws Exception {
        when(drafts.insert(any(TaskDraft.class))).thenAnswer(invocation -> {
            TaskDraft draft = invocation.getArgument(0);
            draft.setId(uid(25));
            return 1;
        });
        mvc.perform(post("/task-drafts").header("Authorization", bearer)
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.data.id").value(uid(25).toString()));
        mvc.perform(post("/task-drafts/" + uid(25) + "/publish").param("draftVersion", "1").header("Authorization",
                bearer)
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void draftsRequireAuthenticationAndVerification() throws Exception {
        mvc.perform(get("/task-drafts"))
                .andExpect(status().isUnauthorized());
        String unverified = "Bearer " + tokens.issueAccessToken(uid(51), UserRole.USER, false, SESSION);
        mvc.perform(post("/task-drafts").header("Authorization", unverified)
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("VERIFICATION_REQUIRED"));
        verifyNoInteractions(drafts);
    }

    @Test
    void editingRequiresCompleteTermsAndRepostingUsesCreation() throws Exception {
        mvc.perform(put("/tasks/" + uid(25))
                        .header("Authorization", bearer).contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/tasks/" + uid(25) + "/resend").header("Authorization", bearer)
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isNotFound());
    }

    @Test
    void authenticatedCancellationReturnsNoContent() throws Exception {
        mvc.perform(post("/tasks/" + uid(25) + "/cancel")).andExpect(status().isUnauthorized());
        mvc.perform(post("/tasks/" + uid(25) + "/cancel").header("Authorization", bearer))
                .andExpect(status().isNoContent()).andExpect(content().string(""));
        verify(tasks).cancelTask(uid(51), uid(25));
    }

    @Test
    void participantsCanSubmitEvidenceButOnlyAdministratorsMayClaimTheDispute() throws Exception {
        var dispute = new TaskDispute();
        dispute.setId(uid(10));
        dispute.setTaskId(uid(25));
        when(disputes.open(uid(51), uid(25), "未完成交付", List.of())).thenReturn(dispute);
        mvc.perform(post("/tasks/" + uid(25) + "/disputes").header("Authorization", bearer)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"reason\":\"未完成交付\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.id").value(uid(10).toString()));
        verify(disputes).open(uid(51), uid(25), "未完成交付", List.of());
        mvc.perform(post("/disputes/" + uid(10) + "/evidence").header("Authorization", bearer)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"note\":\"补充情况\"}"))
                .andExpect(status().isOk());
        verify(disputes).supplement(uid(51), uid(10), "补充情况", List.of());
        var image = png("files", "evidence.png");
        mvc.perform(multipart("/disputes/" + uid(10) + "/evidence/images").file(image).header("Authorization", bearer))
                .andExpect(status().isOk());
        verify(disputes).supplement(uid(51), uid(10), null, List.of(image));
        mvc.perform(post("/admin/disputes/" + uid(10) + "/claim").header("Authorization", bearer))
                .andExpect(status().isForbidden());
    }
}
