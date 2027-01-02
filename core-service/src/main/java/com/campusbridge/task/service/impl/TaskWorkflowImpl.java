package com.campusbridge.task.service.impl;

import com.campusbridge.common.enums.NotificationType;
import com.campusbridge.common.error.BusinessException;
import com.campusbridge.common.error.ErrorCode;
import com.campusbridge.common.error.RecruitmentExpiredException;
import com.campusbridge.common.event.ContentReviewWithdrawn;
import com.campusbridge.common.event.NotificationRequested;
import com.campusbridge.common.spi.ContentTarget;
import com.campusbridge.common.spi.RelatedType;
import com.campusbridge.payment.service.EscrowService;
import com.campusbridge.task.entity.Task;
import com.campusbridge.task.entity.TaskApplication;
import com.campusbridge.task.entity.TaskHistory;
import com.campusbridge.task.enums.ApplicationStatus;
import com.campusbridge.task.enums.CancellationReason;
import com.campusbridge.task.enums.NegotiationExpiry;
import com.campusbridge.task.enums.NegotiationStatus;
import com.campusbridge.task.enums.RewardType;
import com.campusbridge.task.enums.TaskEventType;
import com.campusbridge.task.enums.TaskStatus;
import com.campusbridge.task.mapper.TaskApplicationMapper;
import com.campusbridge.task.mapper.TaskHistoryMapper;
import com.campusbridge.task.mapper.TaskMapper;
import com.campusbridge.task.mapper.TaskNegotiationMapper;
import com.campusbridge.task.service.TaskWorkflow;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class TaskWorkflowImpl implements TaskWorkflow {
    private final TaskMapper tasks;
    private final TaskApplicationMapper applications;
    private final TaskHistoryMapper histories;
    private final ApplicationEventPublisher events;
    private final TaskNegotiationMapper negotiations;
    private final EscrowService escrow;

    @Override
    public Task lock(UUID id) {
        Task task = tasks.selectByIdForUpdate(id);
        if (task == null) {
            throw new BusinessException(ErrorCode.TASK_NOT_FOUND);
        }
        return task;
    }

    @Override
    public void recruitmentTime(Task task, LocalDateTime now) {
        if (!task.getDeadline().isAfter(now)) {
            cancel(task, null, CancellationReason.RECRUITMENT_TIMEOUT, now);
            throw new RecruitmentExpiredException();
        }
    }

    @Override
    public void save(Task task, TaskStatus expected) {
        TaskWorkflow.require(tasks.updateFromStatus(task, expected) == 1);
    }

    @Override
    public void cancelApplications(Task task, List<TaskApplication> rows, LocalDateTime now) {
        for (var row : rows) {
            TaskWorkflow.require(applications.updateStatusById(row.getId(), ApplicationStatus.PENDING,
                    ApplicationStatus.CANCELLED, now) == 1);
            notify(task, null, row.getApplicantId(), NotificationType.APPLICATION_CANCELLED,
                    "任务招募已变更，申请已取消", row.getId());
        }
    }

    @Override
    public void cancel(Task task, UUID actor, CancellationReason reason, LocalDateTime now) {
        var before = task.getStatus();
        if (before == TaskStatus.PENDING_REVIEW) {
            events.publishEvent(new ContentReviewWithdrawn(ContentTarget.TASK, task.getId(), task.getRequesterId()));
        } else if (before == TaskStatus.OPEN) {
            cancelApplications(task, applications.lockPending(task.getId()), now);
        } else if (before == TaskStatus.IN_PROGRESS) {
            expireNegotiation(task, NegotiationExpiry.CANCELLED, now, actor, null);
        } else {
            TaskWorkflow.require(before == TaskStatus.DISPUTED);
        }
        task.setStatus(TaskStatus.CANCELLED);
        task.setCancelledAt(now);
        task.setCancellationReason(reason);
        save(task, before);
        boolean online = task.getRewardType() == RewardType.ONLINE;
        if (online) {
            escrow.refund(task.getId());
        }
        record(task, before, actor, before == TaskStatus.DISPUTED ? TaskEventType.DISPUTE_RESOLVED
                : TaskEventType.CANCELLED, reason.name(), now);
        if (before != TaskStatus.DISPUTED && reason != CancellationReason.MUTUAL_RELEASE) {
            var type = switch (reason) {
                case DELIVERY_TIMEOUT -> NotificationType.DELIVERY_TIMEOUT_CANCELLED;
                case RECRUITMENT_TIMEOUT -> NotificationType.OPEN_TIMEOUT_CANCELLED;
                default -> NotificationType.TASK_CANCELLED;
            };
            String title = online ? "任务已取消，托管报酬已退回发布人" : "任务已取消";
            if (!task.getRequesterId().equals(actor)) {
                notify(task, null, task.getRequesterId(), type, title, null);
            }
            if (task.getProviderId() != null && !task.getProviderId().equals(actor)) {
                notify(task, null, task.getProviderId(), type, title, null);
            }
        }
    }

    @Override
    public void complete(Task task, UUID actor, TaskEventType event, LocalDateTime now, UUID proofId) {
        var before = task.getStatus();
        TaskWorkflow.require(before == TaskStatus.PENDING_CONFIRMATION || before == TaskStatus.DISPUTED);
        task.setStatus(TaskStatus.COMPLETED);
        task.setCompletedAt(now);
        save(task, before);
        boolean online = task.getRewardType() == RewardType.ONLINE;
        if (online) {
            escrow.settle(task.getId(), task.getProviderId());
        }
        record(task, before, actor, event, null, now);
        if (before != TaskStatus.DISPUTED) {
            var type = actor == null ? NotificationType.CONFIRMATION_TIMEOUT_COMPLETED
                    : NotificationType.COMPLETION_CONFIRMED;
            notify(task, actor, task.getProviderId(), type, online ? "任务已完成，报酬已到账" : "任务已完成", proofId);
            if (actor == null) {
                notify(task, null, task.getRequesterId(), type, "任务已自动验收", proofId);
            }
        }
    }

    @Override
    public void record(Task task, TaskStatus before, UUID actor, TaskEventType event, String note, LocalDateTime now,
                       UUID negotiationId, LocalDateTime originalDeadline) {
        var updated = originalDeadline == null ? null : task.getDeliveryDeadline();
        TaskWorkflow.require(histories.insert(new TaskHistory(null, task.getId(), before, task.getStatus(),
                actor, event, note, now, negotiationId, originalDeadline, updated)) == 1);
    }

    @Override
    public boolean expireNegotiation(Task task, NegotiationExpiry reason, LocalDateTime now,
                                     UUID actor, UUID expectedId) {
        var pending = negotiations.lockPending(task.getId());
        if (pending == null || (expectedId != null && !expectedId.equals(pending.getId()))
                || (reason == NegotiationExpiry.TIMEOUT && !pending.expiredAt(now))) {
            return false;
        }
        boolean timedOut = pending.expiredAt(now);
        pending.setStatus(NegotiationStatus.EXPIRED);
        pending.setExpiryReason(timedOut ? NegotiationExpiry.TIMEOUT : reason);
        pending.setHandledAt(timedOut ? pending.getExpiresAt() : now);
        TaskWorkflow.require(negotiations.resolve(pending) == 1);
        record(task, task.getStatus(), null, TaskEventType.NEGOTIATION_EXPIRED, pending.getExpiryReason().name(),
                pending.getHandledAt(), pending.getId(), null);
        if (timedOut || !pending.getInitiatorId().equals(actor)) {
            notify(task, timedOut ? null : actor, pending.getInitiatorId(), NotificationType.NEGOTIATION_EXPIRED,
                    "取消申请已失效", pending.getId());
        }
        return true;
    }

    @Override
    public boolean remindDelivery(Task task, LocalDateTime now) {
        var due = task.getDeliveryDeadline();
        if (task.getDeliveryRemindedAt() != null || due.minusMinutes(30).isAfter(now) || now.isAfter(due)) {
            return false;
        }
        task.setDeliveryRemindedAt(now);
        save(task, TaskStatus.IN_PROGRESS);
        notify(task, null, task.getProviderId(), NotificationType.DELIVERY_REMINDER,
                "请在 " + due.format(DateTimeFormatter.ofPattern("MM月dd日 HH:mm")) + " 前提交完成说明", null);
        return true;
    }

    @Override
    public void notify(Task task, UUID actor, UUID recipient, NotificationType type, String title, UUID detailId) {
        UUID application = null;
        UUID proof = null;
        UUID negotiation = null;
        switch (type) {
            case APPLICATION_CREATED, APPLICATION_ACCEPTED, APPLICATION_REJECTED,
                    APPLICATION_CANCELLED -> application = detailId;
            case NEGOTIATION_REQUESTED, NEGOTIATION_ACCEPTED, NEGOTIATION_REJECTED,
                    NEGOTIATION_WITHDRAWN, NEGOTIATION_EXPIRED -> negotiation = detailId;
            default -> proof = detailId;
        }
        events.publishEvent(new NotificationRequested(recipient, type, title, task.getTitle(),
                RelatedType.TASK, task.getId(), actor, null, negotiation, application, proof));
    }

    @Override
    public void disputeNotice(Task task, UUID actor, UUID recipient, NotificationType type, String title,
                              UUID disputeId) {
        events.publishEvent(new NotificationRequested(recipient, type, title, task.getTitle(),
                RelatedType.DISPUTE, disputeId, actor, null));
    }
}
