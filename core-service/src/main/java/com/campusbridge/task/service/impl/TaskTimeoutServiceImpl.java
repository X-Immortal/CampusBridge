package com.campusbridge.task.service.impl;

import com.campusbridge.common.enums.NotificationType;
import com.campusbridge.task.entity.Task;
import com.campusbridge.task.enums.CancellationReason;
import com.campusbridge.task.enums.NegotiationExpiry;
import com.campusbridge.task.enums.TaskEventType;
import com.campusbridge.task.enums.TaskStatus;
import com.campusbridge.task.mapper.CompletionProofMapper;
import com.campusbridge.task.mapper.TaskWorkflowMapper;
import com.campusbridge.task.service.TaskTimeoutService;
import com.campusbridge.task.service.TaskWorkflow;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.UUID;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

@Service
@Slf4j
public class TaskTimeoutServiceImpl implements TaskTimeoutService {
    private final TaskWorkflow workflow;
    private final TaskWorkflowMapper queries;
    private final CompletionProofMapper proofs;
    private final TransactionTemplate single;

    public TaskTimeoutServiceImpl(TaskWorkflow workflow, TaskWorkflowMapper queries, CompletionProofMapper proofs,
                                  PlatformTransactionManager manager) {
        this.workflow = workflow;
        this.queries = queries;
        this.proofs = proofs;
        single = new TransactionTemplate(manager);
        single.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    @Override
    public int processTimeouts(LocalDateTime scanTime) {
        var now = scanTime.withNano(0);
        UUID cursor = new UUID(0, 0);
        int count = 0;
        List<TaskWorkflowMapper.Due> ids;
        do {
            ids = queries.due(cursor, now);
            for (var candidate : ids) {
                cursor = candidate.id();
                try {
                    if (Boolean.TRUE.equals(single.execute(tx -> process(candidate, now)))) {
                        count++;
                    }
                } catch (RuntimeException ex) {
                    log.error("任务超时处理失败 taskId={}", candidate.id(), ex);
                }
            }
        } while (ids.size() == 100);
        return count;
    }

    private boolean process(TaskWorkflowMapper.Due candidate, LocalDateTime now) {
        var task = workflow.lock(candidate.id());
        if (task.getTermsVersion() != candidate.termsVersion()) {
            return false;
        }
        if (task.getStatus().isCancellable() && !task.getDeadline().isAfter(now)) {
            workflow.cancel(task, null, CancellationReason.RECRUITMENT_TIMEOUT, now);
            return true;
        }
        if (task.getStatus() == TaskStatus.PENDING_CONFIRMATION) {
            return confirm(task, candidate, now);
        }
        if (task.getStatus() != TaskStatus.IN_PROGRESS) {
            return false;
        }
        if (!task.cancellationAt().isAfter(now)) {
            workflow.cancel(task, null, CancellationReason.DELIVERY_TIMEOUT, task.cancellationAt());
            return true;
        }
        boolean expired = candidate.negotiationId() != null && workflow.expireNegotiation(task,
                NegotiationExpiry.TIMEOUT, now, null, candidate.negotiationId());
        if (task.getOverdueRemindedAt() == null && task.getDeliveryDeadline().isBefore(now)) {
            task.setOverdueRemindedAt(now);
            workflow.save(task, TaskStatus.IN_PROGRESS);
            var time = task.cancellationAt().format(DateTimeFormatter.ofPattern("MM月dd日 HH:mm:ss"));
            for (UUID user : new UUID[]{task.getRequesterId(), task.getProviderId()}) {
                workflow.notify(task, null, user, NotificationType.DELIVERY_OVERDUE,
                        "任务已逾期。若仍未提交，任务将在 " + time + " 自动取消", null);
            }
            return true;
        }
        return workflow.remindDelivery(task, now) || expired;
    }

    private boolean confirm(Task task, TaskWorkflowMapper.Due candidate, LocalDateTime now) {
        var proof = proofs.lockPending(task.getId());
        if (proof == null || !proof.getId().equals(candidate.proofId())
                || !proof.getSubmittedAt().equals(candidate.submittedAt())) {
            return false;
        }
        if (!proof.confirmationAt().isAfter(now)) {
            workflow.complete(task, null, TaskEventType.CONFIRMATION_TIMEOUT_COMPLETED, now, proof.getId());
            return true;
        }
        if (proof.getConfirmationRemindedAt() != null || proof.getSubmittedAt().plusHours(24).isAfter(now)) {
            return false;
        }
        proof.setConfirmationRemindedAt(now);
        TaskWorkflow.require(proofs.updateById(proof) == 1);
        workflow.notify(task, null, task.getRequesterId(), NotificationType.CONFIRMATION_TIMEOUT_REMINDER,
                "请及时验收。提交满 48 小时后，系统会自动验收", proof.getId());
        return true;
    }
}
