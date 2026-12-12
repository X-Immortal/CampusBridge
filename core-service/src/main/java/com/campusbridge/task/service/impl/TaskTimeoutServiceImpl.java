package com.campusbridge.task.service.impl;

import com.campusbridge.common.enums.NotificationType;
import com.campusbridge.common.spi.RelatedType;
import com.campusbridge.payment.service.EscrowService;
import com.campusbridge.task.enums.FulfillmentStatus;
import com.campusbridge.task.enums.RewardType;
import com.campusbridge.task.enums.FulfillmentEventType;
import com.campusbridge.task.enums.TaskStatus;
import com.campusbridge.task.mapper.TaskWorkflowMapper;
import com.campusbridge.task.service.FulfillmentOutcome;
import com.campusbridge.task.service.TaskTimeoutService;
import com.campusbridge.task.service.TaskWorkflow;
import java.time.LocalDateTime;
import java.util.List;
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
    private final EscrowService escrow;
    private final FulfillmentOutcome outcome;
    private final TransactionTemplate single;

    public TaskTimeoutServiceImpl(TaskWorkflow workflow, TaskWorkflowMapper queries, EscrowService escrow,
                                  FulfillmentOutcome outcome, PlatformTransactionManager manager) {
        this.workflow = workflow;
        this.queries = queries;
        this.escrow = escrow;
        this.outcome = outcome;
        single = new TransactionTemplate(manager);
        single.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    @Override
    public int processTimeouts(LocalDateTime now) {
        long cursor = 0;
        int count = 0;
        List<Long> ids;
        do {
            ids = queries.due(cursor, now, now.minusHours(24));
            for (long id : ids) {
                cursor = id;
                try {
                    if (Boolean.TRUE.equals(single.execute(tx -> process(id, now)))) {
                        count++;
                    }
                } catch (RuntimeException ex) {
                    log.error("任务超时处理失败 taskId={}", id, ex);
                }
            }
        } while (ids.size() == 100);
        return count;
    }

    private boolean process(long id, LocalDateTime now) {
        var task = workflow.lock(id);
        if (task.getStatus() == TaskStatus.OPEN && !task.getDeadline().isAfter(now)) {
            var last = task.getOpenTimeoutRemindedAt();
            if (last == null) {
                task.setOpenTimeoutRemindedAt(now);
                workflow.save(task, TaskStatus.OPEN);
                workflow.notify(task, null, task.getRequesterId(), NotificationType.OPEN_TIMEOUT_REMINDER,
                        "任务已到招募截止时间", RelatedType.TASK, id);
            } else if (!last.plusHours(24).isAfter(now)) {
                task.setStatus(TaskStatus.CANCELLED);
                workflow.save(task, TaskStatus.OPEN);
                if (task.getRewardType() == RewardType.ONLINE) {
                    escrow.refund(id);
                }
                workflow.notify(task, null, task.getRequesterId(), NotificationType.OPEN_TIMEOUT_CANCELLED,
                        "任务招募超时已取消", RelatedType.TASK, id);
            } else {
                return false;
            }
            return true;
        }
        if (task.getStatus() != TaskStatus.IN_PROGRESS) {
            return false;
        }
        var row = workflow.current(task);
        if (row.getStatus() != FulfillmentStatus.PENDING_CONFIRMATION
                || row.getSubmittedAt().plusHours(24).isAfter(now)) {
            return false;
        }
        var last = row.getConfirmationTimeoutRemindedAt();
        if (last == null) {
            row.setConfirmationTimeoutRemindedAt(now);
            workflow.save(row, FulfillmentStatus.PENDING_CONFIRMATION);
            workflow.notify(task, null, task.getRequesterId(), NotificationType.CONFIRMATION_TIMEOUT_REMINDER,
                    "完成凭证已等待确认 24 小时",
                    RelatedType.FULFILLMENT, row.getId());
        } else if (!last.plusHours(24).isAfter(now)) {
            outcome.finish(task, row, FulfillmentStatus.COMPLETED, true, null,
                    FulfillmentEventType.CONFIRMATION_TIMEOUT_COMPLETED, now);
        } else {
            return false;
        }
        return true;
    }
}
