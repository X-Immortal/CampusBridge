package com.campusbridge.task.service.impl;

import com.campusbridge.common.error.BusinessException;
import com.campusbridge.common.error.ErrorCode;
import com.campusbridge.common.event.NotificationRequested;
import com.campusbridge.common.spi.RelatedType;
import com.campusbridge.task.dto.request.HandleNegotiationRequest;
import com.campusbridge.task.dto.request.ProposeNegotiationRequest;
import com.campusbridge.task.dto.view.NegotiationView;
import com.campusbridge.task.entity.FulfillmentNegotiation;
import com.campusbridge.task.entity.Task;
import com.campusbridge.task.entity.TaskFulfillment;
import com.campusbridge.task.enums.FulfillmentEventType;
import com.campusbridge.task.enums.FulfillmentStatus;
import com.campusbridge.task.enums.NegotiationAction;
import com.campusbridge.task.enums.NegotiationExpiry;
import com.campusbridge.task.enums.NegotiationKind;
import com.campusbridge.task.enums.NegotiationStatus;
import com.campusbridge.task.mapper.FulfillmentNegotiationMapper;
import com.campusbridge.task.service.FulfillmentOutcome;
import com.campusbridge.task.service.NegotiationService;
import com.campusbridge.task.service.TaskWorkflow;
import java.time.LocalDateTime;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
@RequiredArgsConstructor
public class NegotiationServiceImpl implements NegotiationService {
    private final TaskWorkflow workflow;
    private final FulfillmentNegotiationMapper negotiations;
    private final FulfillmentOutcome outcome;
    private final ApplicationEventPublisher events;

    @Override
    public NegotiationView propose(long user, long taskId, long fulfillmentId, ProposeNegotiationRequest form) {
        var task = workflow.lock(taskId);
        var row = current(task, fulfillmentId, user);
        var now = LocalDateTime.now().withNano(0);
        TaskWorkflow.requireBeforeCancellation(row, now);
        var request = new FulfillmentNegotiation();
        request.setFulfillmentId(fulfillmentId);
        request.setInitiatorId(user);
        request.setKind(form.kind());
        request.setReason(form.reason());
        request.setCreatedAt(now);
        request.setExpiresAt(now.plusHours(24));
        request.setStatus(NegotiationStatus.PENDING);
        if (form.kind() == NegotiationKind.EXTEND) {
            var proposed = form.proposedDeadline();
            TaskWorkflow.validate(proposed != null, "请选择新的交付截止时间");
            proposed = proposed.withNano(0);
            validateDeadline(task, row, proposed, now);
            request.setOriginalDeadline(row.getDeliveryDeadline());
            request.setProposedDeadline(proposed);
            if (proposed.isBefore(request.getExpiresAt())) {
                request.setExpiresAt(proposed);
            }
        } else {
            TaskWorkflow.validate(form.proposedDeadline() == null, "解除申请无需填写交付时间");
        }
        var pending = negotiations.lockPending(fulfillmentId);
        if (pending != null && !pending.expiredAt(now)) {
            throw new BusinessException(ErrorCode.TASK_STATE_CONFLICT, "已有协商待答复，请先处理该申请");
        }
        if (pending != null) {
            workflow.expireNegotiation(row, NegotiationExpiry.TIMEOUT, now);
        }
        TaskWorkflow.require(negotiations.insert(request) == 1);
        return record(task, row, request, user, FulfillmentEventType.NEGOTIATION_REQUESTED,
                form.kind() == NegotiationKind.EXTEND ? "申请延期交付" : "申请解除合作", now);
    }

    @Override
    public NegotiationView handle(long user, long taskId, long fulfillmentId, long negotiationId,
                                  HandleNegotiationRequest form) {
        var task = workflow.lock(taskId);
        var row = current(task, fulfillmentId, user);
        var request = negotiations.lockPending(fulfillmentId);
        var now = LocalDateTime.now().withNano(0);
        TaskWorkflow.requireBeforeCancellation(row, now);
        if (request == null || request.getId() != negotiationId || request.expiredAt(now)) {
            throw new BusinessException(ErrorCode.TASK_STATE_CONFLICT, "申请已处理或失效，请查看最新进展");
        }
        if ((user == request.getInitiatorId()) != (form.action() == NegotiationAction.WITHDRAW)) {
            throw new BusinessException(ErrorCode.ACCESS_DENIED);
        }
        TaskWorkflow.validate(form.rejectionReason() == null || form.action() == NegotiationAction.REJECT,
                "仅拒绝时可填写拒绝理由");
        request.setHandlerId(user);
        request.setHandledAt(now);
        request.setRejectionReason(form.rejectionReason());
        request.setStatus(switch (form.action()) {
            case ACCEPT -> NegotiationStatus.ACCEPTED;
            case REJECT -> NegotiationStatus.REJECTED;
            case WITHDRAW -> NegotiationStatus.WITHDRAWN;
        });
        TaskWorkflow.require(negotiations.resolve(request) == 1);
        String kind = request.getKind() == NegotiationKind.EXTEND ? "延期" : "解除合作";
        if (form.action() == NegotiationAction.WITHDRAW) {
            return record(task, row, request, user, FulfillmentEventType.NEGOTIATION_WITHDRAWN,
                    "已撤回" + kind + "申请", now);
        }
        if (form.action() == NegotiationAction.REJECT) {
            return record(task, row, request, user, FulfillmentEventType.NEGOTIATION_REJECTED,
                    "已拒绝" + kind + "申请", now);
        }
        String title;
        if (request.getKind() == NegotiationKind.EXTEND) {
            validateDeadline(task, row, request.getProposedDeadline(), now);
            row.startDeliveryRound(request.getProposedDeadline());
            workflow.save(row, FulfillmentStatus.IN_PROGRESS);
            workflow.remindDelivery(task, row, now);
            title = "已同意延期交付";
        } else {
            title = "已同意解除合作，" + outcome.release(task, row, now);
        }
        return record(task, row, request, user, FulfillmentEventType.NEGOTIATION_ACCEPTED, title, now);
    }

    private TaskFulfillment current(Task task, long fulfillmentId, long user) {
        var row = workflow.current(task);
        TaskWorkflow.require(row.getId() == fulfillmentId && row.getStatus() == FulfillmentStatus.IN_PROGRESS);
        if (user != row.getProviderId() && user != row.getRequesterId()) {
            throw new BusinessException(ErrorCode.ACCESS_DENIED);
        }
        return row;
    }

    private void validateDeadline(Task task, TaskFulfillment row, LocalDateTime proposed, LocalDateTime now) {
        TaskWorkflow.validate(proposed.isAfter(row.getDeliveryDeadline()) && proposed.isAfter(now)
                && !proposed.isAfter(task.getCreatedAt().plusDays(30)), "新期限须晚于原期限和当前时间，且在发单后 30 天内");
    }

    private NegotiationView record(Task task, TaskFulfillment row, FulfillmentNegotiation request, long actor,
                                   FulfillmentEventType event, String title, LocalDateTime now) {
        workflow.recordNegotiation(request, row.getStatus(), actor, event, now);
        long peer = actor == row.getProviderId() ? row.getRequesterId() : row.getProviderId();
        events.publishEvent(new NotificationRequested(peer, event.notificationType(), title, task.getTitle(),
                RelatedType.FULFILLMENT, row.getId(), actor, null, request.getId()));
        return NegotiationView.from(request, now);
    }
}
