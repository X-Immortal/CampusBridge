package com.campusbridge.core.task;

import com.campusbridge.core.task.enums.TaskHistoryEventType;
import com.campusbridge.core.common.BusinessException;
import com.campusbridge.core.common.ErrorCode;
import com.campusbridge.core.task.dto.request.SubmitCompletionRequest;
import com.campusbridge.core.task.entity.CompletionProof;
import com.campusbridge.core.task.entity.Task;
import com.campusbridge.core.task.enums.RewardType;
import com.campusbridge.core.task.enums.TaskStatus;
import com.campusbridge.core.task.mapper.CompletionProofMapper;
import com.campusbridge.core.task.mapper.TaskMapper;
import com.campusbridge.core.credit.service.CreditService;
import com.campusbridge.core.task.service.TaskNotificationService;
import com.campusbridge.core.task.service.TaskHistoryService;
import com.campusbridge.core.task.service.impl.CompletionServiceImpl;
import com.campusbridge.core.file.service.FileService;
import com.campusbridge.core.file.enums.FilePurpose;
import com.campusbridge.core.file.entity.StoredFile;
import com.campusbridge.core.task.mapper.CompletionProofFileMapper;
import org.springframework.mock.web.MockMultipartFile;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class BE09CompletionServiceImplTest {
    private static final Long REQUESTER_ID = 1L;
    private static final Long PROVIDER_ID = 2L;
    private static final Long TASK_ID = 10L;

    @Mock
    private CompletionProofMapper completionProofMapper;

    @Mock
    private FileService fileService;

    @Mock
    private CompletionProofFileMapper proofFiles;

    @Mock
    private TaskMapper taskMapper;

    @Mock
    private TaskHistoryService taskHistoryService;

    @Mock
    private CreditService creditService;

    @Mock
    private TaskNotificationService notificationService;

    private CompletionServiceImpl completionService;

    @BeforeEach
    void setUp() {
        completionService = new CompletionServiceImpl(
                completionProofMapper,
                fileService,
                proofFiles,
                taskMapper,
                taskHistoryService,
                creditService,
                notificationService);
    }

    // ---- submitCompletionProof ----

    @Test
    void submitProofTransitionsInProgressToPendingConfirmation() {
        Task task = task(TASK_ID, REQUESTER_ID, PROVIDER_ID, "IN_PROGRESS", "POINTS", 20);
        when(taskMapper.selectByIdForUpdate(TASK_ID)).thenReturn(task);
        when(completionProofMapper.insert(any(CompletionProof.class))).thenReturn(1);
        when(taskMapper.updateStatusById(
                eq(TASK_ID), eq(TaskStatus.IN_PROGRESS), eq(TaskStatus.PENDING_CONFIRMATION), any()))
                .thenReturn(1);

        CompletionProof proof = completionService.submitCompletionProof(
                PROVIDER_ID, TASK_ID, submitRequest("已完成任务"));

        assertThat(proof.getTaskId()).isEqualTo(TASK_ID);
        assertThat(proof.getSubmitterId()).isEqualTo(PROVIDER_ID);
        verify(taskHistoryService).recordHistory(TASK_ID,
                TaskStatus.IN_PROGRESS, TaskStatus.PENDING_CONFIRMATION, PROVIDER_ID,
                TaskHistoryEventType.COMPLETION_PROOF_SUBMITTED, null);
        verify(notificationService).notifyTaskStatusChanged(
                eq(task), eq(TaskStatus.PENDING_CONFIRMATION), eq(PROVIDER_ID), anyString());
    }

    @Test
    void submitProofRejectsNonProvider() {
        Task task = task(TASK_ID, REQUESTER_ID, PROVIDER_ID, "IN_PROGRESS", "POINTS", 20);
        when(taskMapper.selectByIdForUpdate(TASK_ID)).thenReturn(task);

        assertThatThrownBy(() -> completionService.submitCompletionProof(
                999L, TASK_ID, submitRequest("done")))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.TASK_003_PERMISSION_DENIED);
    }

    @Test
    void submitProofRejectsWrongStatus() {
        Task task = task(TASK_ID, REQUESTER_ID, PROVIDER_ID, "ACCEPTED", "POINTS", 20);
        when(taskMapper.selectByIdForUpdate(TASK_ID)).thenReturn(task);

        assertThatThrownBy(() -> completionService.submitCompletionProof(
                PROVIDER_ID, TASK_ID, submitRequest("done")))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.TASK_002_INVALID_STATUS_TRANSITION);
    }

    @Test
    void submitProofSavesImageReferenceBeforeStateTransition() {
        Task task = task(TASK_ID, REQUESTER_ID, PROVIDER_ID, "IN_PROGRESS", "POINTS", 20);
        StoredFile stored = org.mockito.Mockito.mock(StoredFile.class);
        when(stored.getId()).thenReturn(30L);
        MockMultipartFile image = new MockMultipartFile("files", "proof.png", "image/png", new byte[]{1});
        when(taskMapper.selectByIdForUpdate(TASK_ID)).thenReturn(task);
        when(completionProofMapper.insert(any(CompletionProof.class))).thenAnswer(invocation -> {
            CompletionProof proof = invocation.getArgument(0);
            proof.setId(40L);
            return 1;
        });
        when(fileService.save(PROVIDER_ID, FilePurpose.COMPLETION_PROOF, image)).thenReturn(stored);
        when(proofFiles.insert(40L, 30L, 0)).thenReturn(1);
        when(taskMapper.updateStatusById(
                eq(TASK_ID), eq(TaskStatus.IN_PROGRESS), eq(TaskStatus.PENDING_CONFIRMATION), any())).thenReturn(1);

        completionService.submitCompletionProof(PROVIDER_ID, TASK_ID, submitRequest("已完成并附图"), List.of(image));

        verify(proofFiles).insert(40L, 30L, 0);
    }

    @Test
    void proofImageRejectsThirdPartyAndAnotherTasksProof() {
        when(taskMapper.selectById(TASK_ID))
                .thenReturn(task(TASK_ID, REQUESTER_ID, PROVIDER_ID, "IN_PROGRESS", "POINTS", 20));
        assertThatThrownBy(() -> completionService.readImage(999L, TASK_ID, 40L, 30L))
                .isInstanceOf(BusinessException.class);
        CompletionProof proof = new CompletionProof();
        proof.setTaskId(999L);
        when(completionProofMapper.selectById(40L)).thenReturn(proof);
        assertThatThrownBy(() -> completionService.readImage(REQUESTER_ID, TASK_ID, 40L, 30L))
                .isInstanceOf(BusinessException.class);
        org.mockito.Mockito.verifyNoInteractions(fileService);
    }

    // ---- confirmCompletion ----

    @Test
    void confirmCompletionSettlesPointsReward() {
        Task task = task(TASK_ID, REQUESTER_ID, PROVIDER_ID, "PENDING_CONFIRMATION", "POINTS", 20);
        when(taskMapper.selectByIdForUpdate(TASK_ID)).thenReturn(task);
        when(taskMapper.updateStatusById(
                eq(TASK_ID), eq(TaskStatus.PENDING_CONFIRMATION), eq(TaskStatus.COMPLETED), any()))
                .thenReturn(1);

        completionService.confirmCompletion(REQUESTER_ID, TASK_ID);

        verify(creditService).awardTaskReward(task);
        verify(taskHistoryService).recordHistory(TASK_ID,
                TaskStatus.PENDING_CONFIRMATION, TaskStatus.COMPLETED, REQUESTER_ID,
                TaskHistoryEventType.COMPLETION_CONFIRMED, null);
        verify(notificationService).notifyTaskStatusChanged(
                eq(task), eq(TaskStatus.COMPLETED), eq(REQUESTER_ID), anyString());
    }

    @Test
    void confirmCompletionRejectsNonRequester() {
        Task task = task(TASK_ID, REQUESTER_ID, PROVIDER_ID, "PENDING_CONFIRMATION", "POINTS", 20);
        when(taskMapper.selectByIdForUpdate(TASK_ID)).thenReturn(task);

        assertThatThrownBy(() -> completionService.confirmCompletion(PROVIDER_ID, TASK_ID))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.TASK_003_PERMISSION_DENIED);
    }

    @Test
    void confirmCompletionDelegatesRewardPolicyForNonPointsTask() {
        Task task = task(TASK_ID, REQUESTER_ID, PROVIDER_ID, "PENDING_CONFIRMATION", "CASH", 50);
        when(taskMapper.selectByIdForUpdate(TASK_ID)).thenReturn(task);
        when(taskMapper.updateStatusById(
                eq(TASK_ID), eq(TaskStatus.PENDING_CONFIRMATION), eq(TaskStatus.COMPLETED), any()))
                .thenReturn(1);

        completionService.confirmCompletion(REQUESTER_ID, TASK_ID);

        verify(creditService).awardTaskReward(task);
    }

    // ---- rejectCompletion ----

    @Test
    void rejectCompletionReturnsToInProgress() {
        Task task = task(TASK_ID, REQUESTER_ID, PROVIDER_ID, "PENDING_CONFIRMATION", "POINTS", 20);
        when(taskMapper.selectByIdForUpdate(TASK_ID)).thenReturn(task);
        when(taskMapper.updateStatusById(
                eq(TASK_ID), eq(TaskStatus.PENDING_CONFIRMATION), eq(TaskStatus.IN_PROGRESS), any()))
                .thenReturn(1);

        completionService.rejectCompletion(REQUESTER_ID, TASK_ID, "凭证不充分");

        verify(taskHistoryService).recordHistory(TASK_ID,
                TaskStatus.PENDING_CONFIRMATION, TaskStatus.IN_PROGRESS, REQUESTER_ID,
                TaskHistoryEventType.COMPLETION_REJECTED, "凭证不充分");
        verify(notificationService).notifyTaskStatusChanged(
                eq(task), eq(TaskStatus.IN_PROGRESS), eq(REQUESTER_ID), anyString());
    }

    // ---- disputeCompletion ----

    @Test
    void disputeCompletionMarksTaskDisputed() {
        Task task = task(TASK_ID, REQUESTER_ID, PROVIDER_ID, "PENDING_CONFIRMATION", "POINTS", 20);
        when(taskMapper.selectByIdForUpdate(TASK_ID)).thenReturn(task);
        when(taskMapper.updateStatusById(
                eq(TASK_ID), eq(TaskStatus.PENDING_CONFIRMATION), eq(TaskStatus.DISPUTED), any()))
                .thenReturn(1);

        completionService.disputeCompletion(REQUESTER_ID, TASK_ID, "任务未按要求完成");

        verify(taskHistoryService).recordHistory(TASK_ID,
                TaskStatus.PENDING_CONFIRMATION, TaskStatus.DISPUTED, REQUESTER_ID,
                TaskHistoryEventType.DISPUTED, "任务未按要求完成");
        verify(notificationService).notifyTaskStatusChanged(
                eq(task), eq(TaskStatus.DISPUTED), eq(REQUESTER_ID), anyString());
    }

    @Test
    void disputeCompletionRejectsNonParticipant() {
        Task task = task(TASK_ID, REQUESTER_ID, PROVIDER_ID, "IN_PROGRESS", "POINTS", 20);
        when(taskMapper.selectByIdForUpdate(TASK_ID)).thenReturn(task);

        assertThatThrownBy(() -> completionService.disputeCompletion(999L, TASK_ID, "reason"))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.TASK_003_PERMISSION_DENIED);
    }

    @Test
    void disputeCompletionRejectsWrongStatus() {
        Task task = task(TASK_ID, REQUESTER_ID, PROVIDER_ID, "COMPLETED", "POINTS", 20);
        when(taskMapper.selectByIdForUpdate(TASK_ID)).thenReturn(task);

        assertThatThrownBy(() -> completionService.disputeCompletion(REQUESTER_ID, TASK_ID, "reason"))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.TASK_002_INVALID_STATUS_TRANSITION);
    }

    // ---- helpers ----

    private Task task(Long id, Long requesterId, Long providerId,
                      String status, String rewardType, Integer rewardAmount) {
        Task task = new Task();
        task.setId(id);
        task.setRequesterId(requesterId);
        task.setProviderId(providerId);
        task.setStatus(TaskStatus.valueOf(status));
        task.setRewardType(RewardType.valueOf(rewardType));
        task.setRewardAmount(rewardAmount);
        task.setUpdatedAt(LocalDateTime.now());
        return task;
    }

    private SubmitCompletionRequest submitRequest(String description) {
        SubmitCompletionRequest request = new SubmitCompletionRequest();
        request.setDescription(description);
        return request;
    }
}
