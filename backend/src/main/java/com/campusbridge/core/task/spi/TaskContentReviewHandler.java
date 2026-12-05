package com.campusbridge.core.task.spi;

import com.campusbridge.core.common.spi.ContentReviewHandler;
import com.campusbridge.core.common.spi.ContentTarget;
import com.campusbridge.core.payment.service.EscrowService;
import com.campusbridge.core.task.entity.Task;
import com.campusbridge.core.task.enums.RewardType;
import com.campusbridge.core.task.enums.TaskHistoryEventType;
import com.campusbridge.core.task.enums.TaskStatus;
import com.campusbridge.core.task.service.TaskWorkflow;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@RequiredArgsConstructor
@Transactional
public class TaskContentReviewHandler implements ContentReviewHandler {
    private final TaskWorkflow workflow;
    private final EscrowService escrow;

    @Override
    public ContentTarget targetType() {
        return ContentTarget.TASK;
    }

    @Override
    public void approve(long targetId, long adminId) {
        decide(targetId, adminId, TaskStatus.OPEN, TaskHistoryEventType.MODERATION_APPROVED, null);
    }

    @Override
    public void reject(long targetId, long adminId, String reason) {
        decide(targetId, adminId, TaskStatus.REJECTED, TaskHistoryEventType.MODERATION_REJECTED, reason);
    }

    private void decide(long id, long admin, TaskStatus next, TaskHistoryEventType event, String reason) {
        Task task = workflow.lock(id);
        TaskWorkflow.require(task.getStatus() == TaskStatus.PENDING_REVIEW);
        task.setStatus(next);
        workflow.save(task, TaskStatus.PENDING_REVIEW);
        if (next == TaskStatus.REJECTED && task.getRewardType() == RewardType.POINTS) {
            escrow.refund(id);
        }
        workflow.record(task, null, TaskStatus.PENDING_REVIEW, next, admin, event, reason);
    }
}
