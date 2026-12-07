package com.campusbridge.core.task.service.impl;

import com.campusbridge.core.common.enums.NotificationType;
import com.campusbridge.core.account.service.AccountReadService;
import com.campusbridge.core.common.BusinessException;
import com.campusbridge.core.common.ErrorCode;
import com.campusbridge.core.common.event.NotificationRequested;
import com.campusbridge.core.common.spi.RelatedType;
import com.campusbridge.core.task.entity.FulfillmentHistory;
import com.campusbridge.core.task.entity.Task;
import com.campusbridge.core.task.entity.TaskFulfillment;
import com.campusbridge.core.task.enums.FulfillmentStatus;
import com.campusbridge.core.task.enums.FulfillmentEventType;
import com.campusbridge.core.task.enums.TaskStatus;
import com.campusbridge.core.task.mapper.TaskFulfillmentMapper;
import com.campusbridge.core.task.mapper.TaskMapper;
import com.campusbridge.core.task.mapper.TaskApplicationMapper;
import com.campusbridge.core.task.mapper.FulfillmentHistoryMapper;
import com.campusbridge.core.task.service.TaskWorkflow;
import java.time.LocalDateTime;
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
                actor, event, note, now)) == 1);
    }

    @Override
    public void notify(Long actor, long recipient, NotificationType event, String title, RelatedType type, long id) {
        if (!Objects.equals(actor, recipient)) {
            events.publishEvent(new NotificationRequested(recipient, event, title, title, type, id));
        }
    }
}
