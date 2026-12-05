package com.campusbridge.core.task;

import com.campusbridge.core.task.dto.view.CompletionProofView;
import com.campusbridge.core.task.dto.view.TaskView;
import com.campusbridge.core.task.entity.CompletionProof;
import com.campusbridge.core.task.enums.TaskStatus;
import com.campusbridge.core.task.enums.FulfillmentStatus;
import com.campusbridge.core.task.dto.view.FulfillmentView;
import com.campusbridge.core.task.service.TaskFulfillmentReadService;
import com.campusbridge.core.task.mapper.CompletionProofMapper;
import com.campusbridge.core.review.service.ReviewService;
import com.campusbridge.core.task.mapper.TaskHistoryMapper;
import com.campusbridge.core.task.service.TaskService;
import com.campusbridge.core.task.service.impl.TaskDetailServiceImpl;
import com.campusbridge.core.file.service.FileService;
import com.campusbridge.core.file.dto.view.FileView;
import com.campusbridge.core.task.mapper.CompletionProofFileMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TaskDetailServiceImplTest {
    private static final Long TASK_ID = 10L;
    private static final Long REQUESTER_ID = 1L;
    private static final Long PROVIDER_ID = 2L;

    @Mock
    private TaskService taskService;

    @Mock
    private CompletionProofMapper completionProofMapper;

    @Mock
    private FileService fileService;

    @Mock
    private CompletionProofFileMapper proofFiles;

    @Mock
    private TaskHistoryMapper taskHistoryMapper;

    @Mock
    private ReviewService reviews;

    @Mock private TaskFulfillmentReadService fulfillments;
    private TaskDetailServiceImpl taskDetailService;

    @BeforeEach
    void setUp() {
        taskDetailService = new TaskDetailServiceImpl(
                taskService,
                completionProofMapper,
                fileService,
                proofFiles,
                taskHistoryMapper,
                reviews, fulfillments);
    }

    @Test
    void requesterCanSeeCompletionProofAndAttachments() {
        TaskView task = task();
        CompletionProof proof = proof();
        FileView attachment = new FileView(
                30L, "proof.png", "/api/v1/tasks/10/completion/20/images/30", "image/png", 1L);
        when(taskService.getTaskDetail(TASK_ID, REQUESTER_ID)).thenReturn(task);
        when(fulfillments.readable(TASK_ID, REQUESTER_ID)).thenReturn(
                List.of(new FulfillmentView(8L, PROVIDER_ID, FulfillmentStatus.IN_PROGRESS, null)));
        when(completionProofMapper.selectForFulfillment(8L)).thenReturn(List.of(proof));
        when(proofFiles.selectFileIds(proof.getId()))
                .thenReturn(List.of(30L));
        when(fileService.view(30L, "/api/v1/tasks/10/completion/20/images/30")).thenReturn(attachment);

        var detail = taskDetailService.getTaskDetail(TASK_ID, REQUESTER_ID, null);

        assertThat(detail.completionProof()).isEqualTo(CompletionProofView.from(proof));
        assertThat(detail.attachments()).containsExactly(attachment);
    }

    @Test
    void providerCanSeeOwnCompletionProofAndAttachments() {
        TaskView task = task();
        CompletionProof proof = proof();
        when(taskService.getTaskDetail(TASK_ID, PROVIDER_ID)).thenReturn(task);
        when(fulfillments.readable(TASK_ID, PROVIDER_ID)).thenReturn(
                List.of(new FulfillmentView(8L, PROVIDER_ID, FulfillmentStatus.IN_PROGRESS, null)));
        when(completionProofMapper.selectForFulfillment(8L)).thenReturn(List.of(proof));
        when(proofFiles.selectFileIds(proof.getId()))
                .thenReturn(List.of());

        var detail = taskDetailService.getTaskDetail(TASK_ID, PROVIDER_ID, null);

        assertThat(detail.completionProof()).isEqualTo(CompletionProofView.from(proof));
    }

    @Test
    void unrelatedUserCannotSeeCompletionProof() {
        when(taskService.getTaskDetail(TASK_ID, 99L)).thenReturn(task());

        var detail = taskDetailService.getTaskDetail(TASK_ID, 99L, null);

        assertThat(detail.completionProof()).isNull();
        assertThat(detail.attachments()).isEmpty();
        org.mockito.Mockito.verifyNoInteractions(completionProofMapper);
    }

    private TaskView task() {
        return new TaskView(TASK_ID, REQUESTER_ID, PROVIDER_ID, null, null, null, null, null, null, null, null,
                null, null, null, null, null, null, null, null, null, null, null,
                null, TaskStatus.IN_PROGRESS, null, null);
    }

    private CompletionProof proof() {
        CompletionProof proof = new CompletionProof();
        proof.setId(20L);
        proof.setTaskId(TASK_ID);
        proof.setSubmitterId(PROVIDER_ID);
        proof.setDescription("已送达指定地点");
        return proof;
    }
}
