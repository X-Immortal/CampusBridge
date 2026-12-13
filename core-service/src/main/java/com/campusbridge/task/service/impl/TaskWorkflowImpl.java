package com.campusbridge.task.service.impl;

import com.campusbridge.account.service.AccountReadService;
import com.campusbridge.common.enums.NotificationType;
import com.campusbridge.common.error.BusinessException;
import com.campusbridge.common.error.ErrorCode;
import com.campusbridge.common.event.NotificationRequested;
import com.campusbridge.common.spi.RelatedType;
import com.campusbridge.task.entity.FulfillmentHistory;
import com.campusbridge.task.entity.FulfillmentNegotiation;
import com.campusbridge.task.entity.Task;
import com.campusbridge.task.entity.TaskFulfillment;
import com.campusbridge.task.enums.FulfillmentEventType;
import com.campusbridge.task.enums.FulfillmentStatus;
import com.campusbridge.task.enums.NegotiationExpiry;
import com.campusbridge.task.enums.NegotiationStatus;
import com.campusbridge.task.enums.TaskStatus;
import com.campusbridge.task.mapper.FulfillmentHistoryMapper;
import com.campusbridge.task.mapper.FulfillmentNegotiationMapper;
import com.campusbridge.task.mapper.TaskApplicationMapper;
import com.campusbridge.task.mapper.TaskFulfillmentMapper;
import com.campusbridge.task.mapper.TaskMapper;
import com.campusbridge.task.service.TaskWorkflow;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class TaskWorkflowImpl implements TaskWorkflow {
    private final TaskMapper tasks;
    private final TaskApplicationMapper applications;
    private final AccountReadService accounts;
    private final TaskFulfillmentMapper fulfillments;
    private final FulfillmentHistoryMapper histories;
    private final ApplicationEventPublisher events;
    private final FulfillmentNegotiationMapper negotiations;

    @Override
    public Task lock(long id) {
        Task task = tasks.selectByIdForUpdate(id);
        if (task == null) {
            throw new BusinessException(ErrorCode.TASK_NOT_FOUND);
        }
        return task;
    }

    @Override
    public TaskFulfillment current(Task task) {
        TaskWorkflow.require(task.getStatus() == TaskStatus.IN_PROGRESS && task.getCurrentFulfillmentId() != null);
        TaskFulfillment row = fulfillments.lock(task.getId(), task.getCurrentFulfillmentId());
        TaskWorkflow.require(row != null && row.getStatus().isActive());
        return row;
    }

    @Override
    public void verified(long id) {
        if (!accounts.verified(id)) {
            throw new BusinessException(ErrorCode.VERIFICATION_REQUIRED);
        }
    }

    @Override
    public void save(Task task, TaskStatus expected) {
        TaskWorkflow.require(tasks.updateFromStatus(task, expected) == 1);
        if (task.getStatus() == TaskStatus.CANCELLED || task.getStatus() == TaskStatus.REJECTED) {
            // Application creation and withdrawal take the same task lock.
            applications.cancelPending(task.getId());
        }
    }

    @Override
    public void save(TaskFulfillment attempt, FulfillmentStatus expected) {
        TaskWorkflow.require(fulfillments.updateFromStatus(attempt, expected) == 1);
    }

    @Override
    public void record(long fulfillmentId, FulfillmentStatus before, FulfillmentStatus after, Long actor,
                       FulfillmentEventType event, String note, LocalDateTime now) {
        TaskWorkflow.require(histories.insert(new FulfillmentHistory(null, fulfillmentId, before, after,
                actor, event, note, now, null)) == 1);
    }

    @Override
    public boolean expireNegotiation(TaskFulfillment row, NegotiationExpiry reason, LocalDateTime now) {
        var pending = negotiations.lockPending(row.getId());
        if (pending == null || (reason == NegotiationExpiry.TIMEOUT && !pending.expiredAt(now))) {
            return false;
        }
        boolean timedOut = pending.expiredAt(now);
        pending.setStatus(NegotiationStatus.EXPIRED);
        pending.setExpiryReason(timedOut ? NegotiationExpiry.TIMEOUT : reason);
        pending.setHandledAt(timedOut ? pending.getExpiresAt() : now);
        TaskWorkflow.require(negotiations.resolve(pending) == 1);
        recordNegotiation(pending, row.getStatus(), null, FulfillmentEventType.NEGOTIATION_EXPIRED,
                pending.getHandledAt());
        return true;
    }

    @Override
    public void recordNegotiation(FulfillmentNegotiation negotiation, FulfillmentStatus after, Long actor,
                                  FulfillmentEventType event, LocalDateTime now) {
        TaskWorkflow.require(histories.insert(new FulfillmentHistory(null, negotiation.getFulfillmentId(),
                FulfillmentStatus.IN_PROGRESS, after, actor, event, null, now, negotiation.getId())) == 1);
    }

    @Override
    public void remindDelivery(Task task, TaskFulfillment row, LocalDateTime now) {
        var due = row.getDeliveryDeadline();
        if (row.getDeliveryRemindedAt() == null && !due.minusMinutes(30).isAfter(now) && !now.isAfter(due)) {
            row.setDeliveryRemindedAt(now);
            save(row, FulfillmentStatus.IN_PROGRESS);
            notify(task, null, row.getProviderId(), NotificationType.DELIVERY_REMINDER,
                    "请在 " + due.format(DateTimeFormatter.ofPattern("MM月dd日 HH:mm")) + " 前提交凭证",
                    RelatedType.FULFILLMENT, row.getId());
        }
    }

    @Override
    public void notify(Task task, Long actor, long recipient, NotificationType event, String title,
                       RelatedType type, long id) {
        if (!Objects.equals(actor, recipient)) {
            Long publicActor = event == NotificationType.DISPUTE_RESOLVED ? null : actor;
            events.publishEvent(new NotificationRequested(recipient, event, title, task.getTitle(),
                    type, id, publicActor, null));
        }
    }
}
