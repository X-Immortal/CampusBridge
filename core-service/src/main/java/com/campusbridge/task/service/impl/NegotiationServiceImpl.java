package com.campusbridge.task.service.impl;

import com.campusbridge.common.enums.NotificationType;
import com.campusbridge.common.error.BusinessException;
import com.campusbridge.common.error.ErrorCode;
import com.campusbridge.task.dto.request.HandleNegotiationRequest;
import com.campusbridge.task.dto.request.ProposeNegotiationRequest;
import com.campusbridge.task.dto.view.NegotiationView;
import com.campusbridge.task.entity.Task;
import com.campusbridge.task.entity.TaskNegotiation;
import com.campusbridge.task.enums.CancellationReason;
import com.campusbridge.task.enums.NegotiationAction;
import com.campusbridge.task.enums.NegotiationExpiry;
import com.campusbridge.task.enums.NegotiationStatus;
import com.campusbridge.task.enums.TaskEventType;
import com.campusbridge.task.enums.TaskStatus;
import com.campusbridge.task.mapper.TaskNegotiationMapper;
import com.campusbridge.task.service.NegotiationService;
import com.campusbridge.task.service.TaskWorkflow;
import java.time.LocalDateTime;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional
public class NegotiationServiceImpl implements NegotiationService {
    private final TaskWorkflow workflow;
    private final TaskNegotiationMapper negotiations;

    @Override
    public NegotiationView propose(UUID user, UUID taskId, ProposeNegotiationRequest form) {
        Task task = executing(user, taskId);
        var now = LocalDateTime.now().withNano(0);
        workflow.expireNegotiation(task, NegotiationExpiry.TIMEOUT, now, null, null);
        TaskWorkflow.require(negotiations.lockPending(taskId) == null);
        var row = new TaskNegotiation();
        row.setTaskId(taskId);
        row.setInitiatorId(user);
        row.setReason(form.reason());
        row.setCreatedAt(now);
        row.setExpiresAt(now.plusHours(24));
        row.setStatus(NegotiationStatus.PENDING);
        TaskWorkflow.require(negotiations.insert(row) == 1);
        workflow.record(task, task.getStatus(), user, TaskEventType.NEGOTIATION_REQUESTED, form.reason(),
                now, row.getId(), null);
        workflow.notify(task, user, peer(task, user), NotificationType.NEGOTIATION_REQUESTED,
                "对方申请取消任务", row.getId());
        return NegotiationView.from(row, now);
    }

    @Override
    public NegotiationView handle(UUID user, UUID taskId, UUID negotiationId, HandleNegotiationRequest form) {
        Task task = executing(user, taskId);
        var row = negotiations.lockPending(taskId);
        var now = LocalDateTime.now().withNano(0);
        TaskWorkflow.require(row != null && row.getId().equals(negotiationId) && !row.expiredAt(now));
        if ((row.getInitiatorId().equals(user)) != (form.action() == NegotiationAction.WITHDRAW)) {
            throw new BusinessException(ErrorCode.ACCESS_DENIED);
        }
        TaskWorkflow.validate(form.action() == NegotiationAction.REJECT || form.rejectionReason() == null,
                "拒绝取消申请时才能填写理由");
        var result = switch (form.action()) {
            case WITHDRAW -> new Decision(NegotiationStatus.WITHDRAWN, TaskEventType.NEGOTIATION_WITHDRAWN,
                    NotificationType.NEGOTIATION_WITHDRAWN, "对方撤回了取消申请");
            case ACCEPT -> new Decision(NegotiationStatus.ACCEPTED, TaskEventType.NEGOTIATION_ACCEPTED,
                    NotificationType.NEGOTIATION_ACCEPTED, "对方同意了你的申请，任务已取消");
            case REJECT -> new Decision(NegotiationStatus.REJECTED, TaskEventType.NEGOTIATION_REJECTED,
                    NotificationType.NEGOTIATION_REJECTED, "对方拒绝了你的取消申请");
        };
        row.setStatus(result.status());
        row.setHandlerId(user);
        row.setHandledAt(now);
        row.setRejectionReason(form.rejectionReason());
        TaskWorkflow.require(negotiations.resolve(row) == 1);
        workflow.record(task, task.getStatus(), user, result.event(), form.rejectionReason(), now, row.getId(), null);
        if (form.action() == NegotiationAction.ACCEPT) {
            workflow.cancel(task, user, CancellationReason.MUTUAL_RELEASE, now);
        }
        workflow.notify(task, user, peer(task, user), result.notice(), result.title(), row.getId());
        return NegotiationView.from(row, now);
    }

    private record Decision(NegotiationStatus status, TaskEventType event, NotificationType notice, String title) {
    }

    private Task executing(UUID user, UUID taskId) {
        var task = workflow.lock(taskId);
        if (!task.participant(user)) {
            throw new BusinessException(ErrorCode.ACCESS_DENIED);
        }
        TaskWorkflow.require(task.getStatus() == TaskStatus.IN_PROGRESS);
        TaskWorkflow.requireBeforeCancellation(task, LocalDateTime.now());
        return task;
    }

    private UUID peer(Task task, UUID user) {
        return task.getRequesterId().equals(user) ? task.getProviderId() : task.getRequesterId();
    }
}
