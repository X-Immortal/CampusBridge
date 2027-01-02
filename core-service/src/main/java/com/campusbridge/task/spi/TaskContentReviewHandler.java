package com.campusbridge.task.spi;

import com.campusbridge.common.error.RecruitmentExpiredException;
import com.campusbridge.common.spi.ContentReviewHandler;
import com.campusbridge.common.spi.ContentTarget;
import com.campusbridge.payment.service.EscrowService;
import com.campusbridge.task.entity.Task;
import com.campusbridge.task.enums.RewardType;
import com.campusbridge.task.enums.TaskEventType;
import com.campusbridge.task.enums.TaskStatus;
import com.campusbridge.task.service.TaskWorkflow;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@RequiredArgsConstructor
@Transactional(noRollbackFor = RecruitmentExpiredException.class)
public class TaskContentReviewHandler implements ContentReviewHandler {
    private final TaskWorkflow workflow;
    private final EscrowService escrow;

    @Override
    public ContentTarget targetType() {
        return ContentTarget.TASK;
    }

    @Override
    public void lockForDecision(UUID targetId, Map<String, Object> snapshot) {
        var task = workflow.lock(targetId);
        TaskWorkflow.require(task.getStatus() == TaskStatus.PENDING_REVIEW
                && String.valueOf(task.getTermsVersion()).equals(String.valueOf(snapshot.get("termsVersion"))));
    }

    @Override
    public void approve(UUID targetId, UUID adminId) {
        decide(targetId, TaskStatus.OPEN, adminId, null);
    }

    @Override
    public void reject(UUID targetId, UUID adminId, String reason) {
        decide(targetId, TaskStatus.REJECTED, adminId, reason);
    }

    private void decide(UUID id, TaskStatus next, UUID admin, String reason) {
        Task task = workflow.lock(id);
        TaskWorkflow.require(task.getStatus() == TaskStatus.PENDING_REVIEW);
        var now = LocalDateTime.now().withNano(0);
        workflow.recruitmentTime(task, now);
        task.setRejectionReason(reason);
        task.setStatus(next);
        workflow.record(task, TaskStatus.PENDING_REVIEW, admin,
                next == TaskStatus.OPEN ? TaskEventType.APPROVED : TaskEventType.REJECTED, reason, now);
        workflow.save(task, TaskStatus.PENDING_REVIEW);
        if (next == TaskStatus.REJECTED && task.getRewardType() == RewardType.ONLINE) {
            escrow.refund(id);
        }
    }
}
