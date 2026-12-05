package com.campusbridge.core.integration;

import com.campusbridge.core.account.entity.User;
import com.campusbridge.core.account.enums.UserRole;
import com.campusbridge.core.account.mapper.UserMapper;
import com.campusbridge.core.account.security.JwtTokenIssuer;
import com.campusbridge.core.task.entity.TaskDispute;
import com.campusbridge.core.task.entity.TaskFulfillment;
import com.campusbridge.core.task.enums.FulfillmentStatus;
import com.campusbridge.core.task.service.DisputeService;
import com.campusbridge.core.task.service.TaskApplicationService;
import com.campusbridge.core.task.service.TaskService;
import com.campusbridge.core.task.dto.request.ResendTaskRequest;
import java.time.LocalDateTime;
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

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class TaskWorkflowIntegrationTest extends AuthenticatedSessionFixture {
    @Autowired private MockMvc mvc;
    @Autowired private JwtTokenIssuer tokens;
    @MockitoBean private UserMapper users;
    @MockitoBean private TaskApplicationService matching;
    @MockitoBean private TaskService tasks;
    @MockitoBean private DisputeService disputes;
    private String bearer;

    @BeforeEach
    void session() {
        var user = new User();
        user.setId(51L);
        user.setEnabled(1);
        user.setRole(UserRole.USER);
        when(users.selectSessionIdentity(51L)).thenReturn(user);
        bearer = "Bearer " + tokens.issueAccessToken(51L, UserRole.USER, SESSION);
    }

    @Test
    void directAcceptanceReturnsTheActiveFulfillment() throws Exception {
        var row = new TaskFulfillment();
        row.setId(72L);
        row.setStatus(FulfillmentStatus.IN_PROGRESS);
        when(matching.acceptDirect(51, 25)).thenReturn(row);
        mvc.perform(post("/api/v1/tasks/25/accept")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/v1/tasks/25/accept").header("Authorization", bearer))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.id").value(72))
                .andExpect(jsonPath("$.data.status").value("IN_PROGRESS"));
    }

    @Test
    void draftAndFormalPublishUseDifferentValidationRules() throws Exception {
        mvc.perform(post("/api/v1/tasks/drafts").header("Authorization", bearer)
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isCreated());
        mvc.perform(post("/api/v1/tasks/25/publish").header("Authorization", bearer)
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void cancellationTakesAnOptionalReasonAndResendRequiresAFutureDeadline() throws Exception {
        mvc.perform(post("/api/v1/tasks/25/cancel").header("Authorization", bearer))
                .andExpect(status().isNoContent()).andExpect(content().string(""));
        verify(tasks).cancelTask(51L, 25L, null);
        mvc.perform(post("/api/v1/tasks/25/cancel").header("Authorization", bearer)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"reason\":\"计划取消\"}"))
                .andExpect(status().isNoContent());
        verify(tasks).cancelTask(51L, 25L, "计划取消");
        mvc.perform(post("/api/v1/tasks/25/resend").header("Authorization", bearer)
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest());
        LocalDateTime deadline = LocalDateTime.now().plusDays(1).withNano(0);
        mvc.perform(post("/api/v1/tasks/25/resend").header("Authorization", bearer)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"deadline\":\"" + deadline + "\"}"))
                .andExpect(status().isOk());
        verify(tasks).resendTask(51L, 25L, new ResendTaskRequest(deadline));
    }

    @Test
    void participantsCanSubmitEvidenceButOnlyAdministratorsMayClaimTheDispute() throws Exception {
        var dispute = new TaskDispute();
        dispute.setId(10L);
        dispute.setTaskId(25L);
        when(disputes.open(51, 25, "未完成交付", List.of())).thenReturn(dispute);
        mvc.perform(post("/api/v1/tasks/25/disputes").header("Authorization", bearer)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"reason\":\"未完成交付\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.id").value(10));
        verify(disputes).open(51, 25, "未完成交付", List.of());
        mvc.perform(post("/api/v1/disputes/10/evidence").header("Authorization", bearer)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"note\":\"补充情况\"}"))
                .andExpect(status().isOk());
        verify(disputes).supplement(51, 10, "补充情况", List.of());
        var image = new org.springframework.mock.web.MockMultipartFile("files", "evidence.png", "image/png",
                new byte[]{1});
        mvc.perform(multipart("/api/v1/disputes/10/evidence/images").file(image).header("Authorization", bearer))
                .andExpect(status().isOk());
        verify(disputes).supplement(51, 10, null, List.of(image));
        mvc.perform(post("/api/v1/admin/disputes/10/claim").header("Authorization", bearer))
                .andExpect(status().isForbidden());
    }
}
