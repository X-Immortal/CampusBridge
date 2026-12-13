package com.campusbridge.task.service.impl;

import com.campusbridge.common.spi.RelatedType;
import com.campusbridge.credit.service.CreditLedger;
import com.campusbridge.payment.service.EscrowService;
import com.campusbridge.task.entity.Task;
import com.campusbridge.task.entity.TaskFulfillment;
import com.campusbridge.task.enums.ApplicationStatus;
import com.campusbridge.task.enums.FulfillmentEventType;
import com.campusbridge.task.enums.FulfillmentStatus;
import com.campusbridge.task.enums.MatchingMode;
import com.campusbridge.task.enums.NegotiationExpiry;
import com.campusbridge.task.enums.RewardType;
import com.campusbridge.task.enums.TaskStatus;
import com.campusbridge.task.mapper.TaskApplicationMapper;
import com.campusbridge.task.service.FulfillmentOutcome;
import com.campusbridge.task.service.TaskWorkflow;
import java.time.LocalDateTime;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class FulfillmentOutcomeImpl implements FulfillmentOutcome {
    private final TaskWorkflow workflow;
    private final EscrowService escrow;
    private final CreditLedger credit;
    private final TaskApplicationMapper applications;

    @Override
    public String release(Task task, TaskFulfillment row, LocalDateTime now) {
        boolean reopen = now.isBefore(task.getDeadline());
        close(task, row, now, FulfillmentStatus.WITHDRAWN, reopen ? TaskStatus.OPEN : TaskStatus.CANCELLED);
        if (task.getMatchingMode() == MatchingMode.APPLICATION) {
            var application = applications.selectByTaskIdAndApplicantId(task.getId(), row.getProviderId());
            TaskWorkflow.require(application != null && application.getStatus() == ApplicationStatus.ACCEPTED);
            TaskWorkflow.require(applications.updateStatusById(application.getId(), ApplicationStatus.ACCEPTED,
                    ApplicationStatus.CANCELLED, now) == 1);
        }
        boolean online = task.getRewardType() == RewardType.ONLINE;
        if (reopen) {
            return online ? "恢复招募，报酬继续冻结" : "恢复招募";
        }
        return online ? "任务已取消，报酬已退回" : "任务已取消";
    }

    @Override
    public void cancelOverdue(Task task, TaskFulfillment row, LocalDateTime now) {
        workflow.expireNegotiation(row, NegotiationExpiry.CANCELLED, now);
        close(task, row, now, FulfillmentStatus.TERMINATED, TaskStatus.CANCELLED);
        var event = FulfillmentEventType.DELIVERY_TIMEOUT_CANCELLED;
        workflow.record(row.getId(), FulfillmentStatus.IN_PROGRESS, row.getStatus(), null, event, null, now);
        String title = "交付超时，任务已取消" + (task.getRewardType() == RewardType.ONLINE ? "，报酬已退回" : "");
        for (long user : new long[]{row.getRequesterId(), row.getProviderId()}) {
            workflow.notify(task, null, user, event, title, RelatedType.FULFILLMENT, row.getId());
        }
    }

    private void close(Task task, TaskFulfillment row, LocalDateTime now, FulfillmentStatus status, TaskStatus next) {
        var previous = row.getStatus();
        row.setStatus(status);
        row.setClosedAt(now);
        workflow.save(row, previous);
        task.setStatus(next);
        task.setCurrentFulfillmentId(null);
        workflow.save(task, TaskStatus.IN_PROGRESS);
        if (next == TaskStatus.CANCELLED && task.getRewardType() == RewardType.ONLINE) {
            escrow.refund(task.getId());
        }
    }

    @Override
    public void finish(Task task, TaskFulfillment attempt, FulfillmentStatus next, boolean rewardRequester,
                       Long actor, FulfillmentEventType event, LocalDateTime now) {
        FulfillmentStatus previous = attempt.getStatus();
        boolean completed = next.isCompleted();
        attempt.setClosedAt(now);
        if (completed) {
            attempt.setCompletedAt(now);
        }
        attempt.setStatus(next);
        workflow.save(attempt, previous);
        task.setStatus(completed ? TaskStatus.COMPLETED : TaskStatus.TERMINATED);
        workflow.save(task, TaskStatus.IN_PROGRESS);
        if (task.getRewardType() == RewardType.ONLINE) {
            if (completed) {
                escrow.settle(task.getId(), attempt.getProviderId());
            } else {
                escrow.refund(task.getId());
            }
        }
        if (completed) {
            credit.complete(task.getRequesterId(), attempt.getProviderId(), attempt.getId(), rewardRequester);
        }
        workflow.record(attempt.getId(), previous, next, actor, event, null, now);
        if (event != FulfillmentEventType.DISPUTE_RESOLVED) {
            for (long user : new long[]{attempt.getRequesterId(), attempt.getProviderId()}) {
                workflow.notify(task, actor, user, event, completed ? "履约已完成" : "履约已终止",
                        RelatedType.FULFILLMENT, attempt.getId());
            }
        }
    }
}
