package com.campusbridge.task;

import com.campusbridge.common.error.ErrorCode;
import com.campusbridge.task.entity.CompletionProof;
import com.campusbridge.task.entity.Task;
import com.campusbridge.task.service.TaskWorkflow;
import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;

import static com.campusbridge.support.BusinessAssertions.assertRejected;
import static org.assertj.core.api.Assertions.assertThat;

class TaskTimeoutServiceTest {
    @Test
    void deliveryIsAllowedUntilTheExactCancellationBoundary() {
        var task = new Task();
        var due = LocalDateTime.of(2026, 12, 1, 18, 0);
        task.setDeliveryDeadline(due);
        TaskWorkflow.requireBeforeCancellation(task, due);
        TaskWorkflow.requireBeforeCancellation(task, due.plusDays(1).minusSeconds(1));
        assertRejected(ErrorCode.TASK_STATE_CONFLICT,
                () -> TaskWorkflow.requireBeforeCancellation(task, due.plusDays(1)));
        task.changeDeadline(due.plusHours(2));
        TaskWorkflow.requireBeforeCancellation(task, due.plusDays(1));
    }

    @Test
    void delayedReminderDoesNotMoveAutomaticConfirmation() {
        var proof = new CompletionProof();
        var now = LocalDateTime.now();
        proof.setSubmittedAt(now);
        proof.setConfirmationRemindedAt(now.plusHours(30));
        assertThat(proof.confirmationAt()).isEqualTo(now.plusHours(48));
    }
}
