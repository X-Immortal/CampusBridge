package com.campusbridge.task;

import com.campusbridge.common.enums.NotificationType;
import com.campusbridge.common.spi.RelatedType;
import com.campusbridge.payment.service.EscrowService;
import com.campusbridge.task.entity.Task;
import com.campusbridge.task.entity.TaskFulfillment;
import com.campusbridge.task.enums.FulfillmentEventType;
import com.campusbridge.task.enums.FulfillmentStatus;
import com.campusbridge.task.enums.RewardType;
import com.campusbridge.task.enums.TaskStatus;
import com.campusbridge.task.mapper.TaskWorkflowMapper;
import com.campusbridge.task.service.FulfillmentOutcome;
import com.campusbridge.task.service.TaskWorkflow;
import com.campusbridge.task.service.impl.TaskTimeoutServiceImpl;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.SimpleTransactionStatus;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class TaskTimeoutServiceTest {
    private static final long TASK_ID = 11L;
    private static final long REQUESTER_ID = 17L;
    private static final long FULFILLMENT_ID = 19L;
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 11, 1, 12, 0);

    private final TaskWorkflow workflow = mock(TaskWorkflow.class);
    private final TaskWorkflowMapper queries = mock(TaskWorkflowMapper.class);
    private final EscrowService escrow = mock(EscrowService.class);
    private final FulfillmentOutcome outcome = mock(FulfillmentOutcome.class);
    private final TaskTimeoutServiceImpl service;

    TaskTimeoutServiceTest() {
        var manager = mock(PlatformTransactionManager.class);
        when(manager.getTransaction(any())).thenAnswer(invocation -> new SimpleTransactionStatus());
        service = new TaskTimeoutServiceImpl(workflow, queries, escrow, outcome, manager);
    }

    @Test
    void openTaskRemindsAtDeadlineAndCancelsExactlyOneDayAfterReminder() {
        var task = task(TaskStatus.OPEN);
        task.setDeadline(NOW);
        task.setRewardType(RewardType.ONLINE);

        assertThat(scanCandidate(NOW.minusSeconds(1))).isZero();
        assertThat(task.getOpenTimeoutRemindedAt()).isNull();

        assertThat(scanCandidate(NOW)).isOne();
        assertThat(task.getStatus()).isEqualTo(TaskStatus.OPEN);
        assertThat(task.getOpenTimeoutRemindedAt()).isEqualTo(NOW);
        verify(workflow).save(task, TaskStatus.OPEN);
        verify(workflow).notify(eq(task), isNull(), eq(REQUESTER_ID), eq(NotificationType.OPEN_TIMEOUT_REMINDER),
                anyString(), eq(RelatedType.TASK), eq(TASK_ID));

        assertThat(scanCandidate(NOW.plusHours(24).minusSeconds(1))).isZero();
        assertThat(task.getStatus()).isEqualTo(TaskStatus.OPEN);
        verifyNoInteractions(escrow, outcome);

        assertThat(scanCandidate(NOW.plusHours(24))).isOne();
        assertThat(task.getStatus()).isEqualTo(TaskStatus.CANCELLED);
        verify(escrow).refund(TASK_ID);
        verify(workflow).notify(eq(task), isNull(), eq(REQUESTER_ID), eq(NotificationType.OPEN_TIMEOUT_CANCELLED),
                anyString(), eq(RelatedType.TASK), eq(TASK_ID));
        verifyNoInteractions(outcome);
    }

    @Test
    void pendingConfirmationRemindsAndFinishesAtTheTwoOneDayBoundaries() {
        var task = task(TaskStatus.IN_PROGRESS);
        var fulfillment = new TaskFulfillment();
        fulfillment.setId(FULFILLMENT_ID);
        fulfillment.setStatus(FulfillmentStatus.PENDING_CONFIRMATION);
        fulfillment.setSubmittedAt(NOW);
        when(workflow.current(task)).thenReturn(fulfillment);
        var reminderTime = NOW.plusHours(24);
        var finishTime = reminderTime.plusHours(24);

        assertThat(scanCandidate(reminderTime.minusSeconds(1))).isZero();
        assertThat(fulfillment.getConfirmationTimeoutRemindedAt()).isNull();

        assertThat(scanCandidate(reminderTime)).isOne();
        assertThat(fulfillment.getConfirmationTimeoutRemindedAt()).isEqualTo(reminderTime);
        verify(workflow).save(fulfillment, FulfillmentStatus.PENDING_CONFIRMATION);
        verify(workflow).notify(eq(task), isNull(), eq(REQUESTER_ID),
                eq(NotificationType.CONFIRMATION_TIMEOUT_REMINDER), anyString(),
                eq(RelatedType.FULFILLMENT), eq(FULFILLMENT_ID));

        assertThat(scanCandidate(finishTime.minusSeconds(1))).isZero();
        verifyNoInteractions(escrow, outcome);

        assertThat(scanCandidate(finishTime)).isOne();
        verify(outcome).finish(task, fulfillment, FulfillmentStatus.COMPLETED, true, null,
                FulfillmentEventType.CONFIRMATION_TIMEOUT_COMPLETED, finishTime);
    }

    private Task task(TaskStatus status) {
        var task = new Task();
        task.setId(TASK_ID);
        task.setRequesterId(REQUESTER_ID);
        task.setStatus(status);
        when(workflow.lock(TASK_ID)).thenReturn(task);
        return task;
    }

    private int scanCandidate(LocalDateTime time) {
        when(queries.due(0, time, time.minusHours(24))).thenReturn(List.of(TASK_ID));
        return service.processTimeouts(time);
    }
}
