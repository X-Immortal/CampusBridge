package com.campusbridge.task.service.impl;

import com.campusbridge.task.service.FulfillmentOutcome;
import com.campusbridge.task.service.TaskWorkflow;
import com.campusbridge.common.spi.RelatedType;
import com.campusbridge.credit.service.CreditLedger;
import com.campusbridge.payment.service.EscrowService;
import com.campusbridge.task.entity.Task;
import com.campusbridge.task.entity.TaskFulfillment;
import com.campusbridge.task.enums.FulfillmentStatus;
import com.campusbridge.task.enums.RewardType;
import com.campusbridge.task.enums.FulfillmentEventType;
import com.campusbridge.task.enums.TaskStatus;
import java.time.LocalDateTime;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class FulfillmentOutcomeImpl implements FulfillmentOutcome {
    private final TaskWorkflow workflow;
    private final EscrowService escrow;
    private final CreditLedger credit;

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
