package com.campusbridge.core.task.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.campusbridge.core.account.service.AccountReadService;
import com.campusbridge.core.common.BusinessException;
import com.campusbridge.core.common.ErrorCode;
import com.campusbridge.core.common.event.NotificationRequested;
import com.campusbridge.core.common.spi.RelatedType;
import com.campusbridge.core.task.entity.Task;
import com.campusbridge.core.task.entity.TaskFulfillment;
import com.campusbridge.core.task.enums.FulfillmentStatus;
import com.campusbridge.core.task.enums.TaskHistoryEventType;
import com.campusbridge.core.task.enums.TaskStatus;
import com.campusbridge.core.task.mapper.TaskFulfillmentMapper;
import com.campusbridge.core.task.mapper.TaskMapper;
import com.campusbridge.core.task.mapper.TaskWorkflowMapper;
import java.time.LocalDateTime;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class TaskWorkflow {
    private final TaskMapper tasks;
    private final AccountReadService accounts;
    private final TaskFulfillmentMapper fulfillments;
    private final TaskWorkflowMapper workflow;
    private final ApplicationEventPublisher events;

    public Task lock(long id) {
        Task task = tasks.selectByIdForUpdate(id);
        if (task == null) {
            throw new BusinessException(ErrorCode.TASK_NOT_FOUND);
        }
        return task;
    }

    public TaskFulfillment current(Task task) {
        require(task.getStatus() == TaskStatus.IN_PROGRESS && task.getCurrentFulfillmentId() != null);
        TaskFulfillment row = workflow.lockFulfillment(task.getId(), task.getCurrentFulfillmentId());
        require(row != null);
        return row;
    }

    public void verified(long id) {
        if (!accounts.verified(id)) {
            throw new BusinessException(ErrorCode.VERIFICATION_REQUIRED);
        }
    }

    public void save(Task task, TaskStatus expected) {
        task.setUpdatedAt(LocalDateTime.now());
        require(tasks.update(task, Wrappers.<Task>lambdaUpdate()
                .eq(Task::getId, task.getId()).eq(Task::getStatus, expected)) == 1);
    }

    public void save(TaskFulfillment attempt, FulfillmentStatus expected) {
        attempt.setUpdatedAt(LocalDateTime.now());
        require(fulfillments.update(attempt, Wrappers.<TaskFulfillment>lambdaUpdate()
                .eq(TaskFulfillment::getId, attempt.getId()).eq(TaskFulfillment::getStatus, expected)) == 1);
    }

    public void record(Task task, Long fid, Enum<?> before, Enum<?> after, Long actor, TaskHistoryEventType event,
                       String note) {
        record(task, fid, before, after, actor, event, note, LocalDateTime.now());
    }

    public void record(Task task, Long fid, Enum<?> before, Enum<?> after, Long actor, TaskHistoryEventType event,
                       String note, LocalDateTime now) {
        require(workflow.record(task.getId(), fid, before == null ? null : before.name(), after.name(),
                actor, event, note, now) == 1);
    }

    public void notify(Long actor, long recipient, TaskHistoryEventType event, String title,
                       RelatedType type, long id) {
        notify(actor, recipient, event.name(), title, type, id);
    }

    public void notify(Long actor, long recipient, String event, String title, RelatedType type, long id) {
        if (!Objects.equals(actor, recipient)) {
            events.publishEvent(new NotificationRequested(recipient, event, title, title, type, id));
        }
    }

    public static void owner(long actual, long expected) {
        if (actual != expected) {
            throw new BusinessException(ErrorCode.ACCESS_DENIED);
        }
    }

    public static void require(boolean valid) {
        if (!valid) {
            throw new BusinessException(ErrorCode.TASK_STATE_CONFLICT);
        }
    }

    public static void validate(boolean valid, String message) {
        if (!valid) {
            throw new BusinessException(ErrorCode.INVALID_REQUEST, message);
        }
    }
}
