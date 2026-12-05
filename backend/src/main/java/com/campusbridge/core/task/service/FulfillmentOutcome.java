package com.campusbridge.core.task.service;

import com.campusbridge.core.common.spi.RelatedType;
import com.campusbridge.core.credit.service.CreditLedger;
import com.campusbridge.core.payment.service.EscrowService;
import com.campusbridge.core.task.entity.Task;
import com.campusbridge.core.task.entity.TaskFulfillment;
import com.campusbridge.core.task.enums.FulfillmentStatus;
import com.campusbridge.core.task.enums.RewardType;
import com.campusbridge.core.task.enums.TaskHistoryEventType;
import com.campusbridge.core.task.enums.TaskStatus;
import java.time.LocalDateTime;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class FulfillmentOutcome {
    private final TaskWorkflow workflow;
    private final EscrowService escrow;
    private final CreditLedger credit;

    public void finish(Task task, TaskFulfillment attempt, FulfillmentStatus next, boolean rewardRequester,
                       Long actor, TaskHistoryEventType event) {
        finish(task, attempt, next, rewardRequester, actor, event, LocalDateTime.now());
    }

    public void finish(Task task, TaskFulfillment attempt, FulfillmentStatus next, boolean rewardRequester,
                       Long actor, TaskHistoryEventType event, LocalDateTime now) {
        FulfillmentStatus previous = attempt.getStatus();
        boolean completed = next == FulfillmentStatus.COMPLETED || next == FulfillmentStatus.DISPUTE_COMPLETED;
        attempt.setClosedAt(now);
        if (completed) {
            attempt.setCompletedAt(now);
        }
        attempt.setStatus(next);
        workflow.save(attempt, previous);
        task.setStatus(completed ? TaskStatus.COMPLETED : TaskStatus.TERMINATED);
        workflow.save(task, TaskStatus.IN_PROGRESS);
        if (task.getRewardType() == RewardType.POINTS) {
            if (completed) {
                escrow.settle(task.getId(), attempt.getProviderId());
            } else {
                escrow.refund(task.getId());
            }
        }
        if (completed) {
            credit.complete(task.getRequesterId(), attempt.getProviderId(), attempt.getId(), rewardRequester);
        }
        workflow.record(task, attempt.getId(), previous, next, actor, event, null, now);
        for (long user : new long[]{attempt.getRequesterId(), attempt.getProviderId()}) {
            workflow.notify(actor, user, event, completed ? "履约已完成" : "履约已终止",
                    RelatedType.FULFILLMENT, attempt.getId());
        }
    }
}
