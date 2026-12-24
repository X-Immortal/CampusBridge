package com.campusbridge.integration;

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
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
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
        bearer = "Bearer " + tokens.issueAccessToken(51L, UserRole.USER, true, SESSION);
    }

    @Test
    void directAcceptanceRequiresTheVersionAndReturnsTheTask() throws Exception {
        var row = new Task();
        row.setId(25L);
        row.setStatus(TaskStatus.IN_PROGRESS);
        when(matching.acceptDirect(51, 25, 1)).thenReturn(com.campusbridge.task.dto.view.TaskView.from(row));
        mvc.perform(post("/tasks/25/accept")).andExpect(status().isUnauthorized());
        mvc.perform(post("/tasks/25/accept").header("Authorization", bearer))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/tasks/25/accept").header("Authorization", bearer)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"termsVersion\":1}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.id").value(25))
                .andExpect(jsonPath("$.data.status").value("IN_PROGRESS"));
    }

    @Test
    void draftAndFormalPublishUseDifferentValidationRules() throws Exception {
        when(drafts.insert(any(TaskDraft.class))).thenAnswer(invocation -> {
            TaskDraft draft = invocation.getArgument(0);
            draft.setId(25L);
            return 1;
        });
        mvc.perform(post("/task-drafts").header("Authorization", bearer)
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.data.id").value(25));
        mvc.perform(post("/task-drafts/25/publish").param("draftVersion", "1").header("Authorization", bearer)
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void draftsRequireAuthenticationAndVerification() throws Exception {
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get("/task-drafts"))
                .andExpect(status().isUnauthorized());
        String unverified = "Bearer " + tokens.issueAccessToken(51L, UserRole.USER, false, SESSION);
        mvc.perform(post("/task-drafts").header("Authorization", unverified)
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("VERIFICATION_REQUIRED"));
        verifyNoInteractions(drafts);
    }

    @Test
    void editingRequiresCompleteTermsAndRepostingUsesCreation() throws Exception {
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put("/tasks/25")
                        .header("Authorization", bearer).contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/tasks/25/resend").header("Authorization", bearer)
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isNotFound());
    }

    @Test
    void authenticatedCancellationReturnsNoContent() throws Exception {
        mvc.perform(post("/tasks/25/cancel")).andExpect(status().isUnauthorized());
        mvc.perform(post("/tasks/25/cancel").header("Authorization", bearer))
                .andExpect(status().isNoContent()).andExpect(content().string(""));
        verify(tasks).cancelTask(51L, 25L);
    }

    @Test
    void participantsCanSubmitEvidenceButOnlyAdministratorsMayClaimTheDispute() throws Exception {
        var dispute = new TaskDispute();
        dispute.setId(10L);
        dispute.setTaskId(25L);
        when(disputes.open(51, 25, "未完成交付", List.of())).thenReturn(dispute);
        mvc.perform(post("/tasks/25/disputes").header("Authorization", bearer)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"reason\":\"未完成交付\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.id").value(10));
        verify(disputes).open(51, 25, "未完成交付", List.of());
        mvc.perform(post("/disputes/10/evidence").header("Authorization", bearer)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"note\":\"补充情况\"}"))
                .andExpect(status().isOk());
        verify(disputes).supplement(51, 10, "补充情况", List.of());
        var image = new org.springframework.mock.web.MockMultipartFile("files", "evidence.png", "image/png",
                new byte[]{1});
        mvc.perform(multipart("/disputes/10/evidence/images").file(image).header("Authorization", bearer))
                .andExpect(status().isOk());
        verify(disputes).supplement(51, 10, null, List.of(image));
        mvc.perform(post("/admin/disputes/10/claim").header("Authorization", bearer))
                .andExpect(status().isForbidden());
    }
}
