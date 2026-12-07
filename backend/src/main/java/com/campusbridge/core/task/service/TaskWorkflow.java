package com.campusbridge.core.task.service;

import com.campusbridge.core.common.enums.NotificationType;
import com.campusbridge.core.common.BusinessException;
import com.campusbridge.core.common.ErrorCode;
import com.campusbridge.core.common.spi.RelatedType;
import com.campusbridge.core.task.entity.Task;
import com.campusbridge.core.task.entity.TaskFulfillment;
import com.campusbridge.core.task.enums.FulfillmentStatus;
import com.campusbridge.core.task.enums.FulfillmentEventType;
import com.campusbridge.core.task.enums.TaskStatus;
import java.time.LocalDateTime;

public interface TaskWorkflow {
    Task lock(long id);

    TaskFulfillment current(Task task);

    void verified(long userId);

    void save(Task task, TaskStatus expected);

    void save(TaskFulfillment fulfillment, FulfillmentStatus expected);

    default void record(long fulfillmentId, FulfillmentStatus before, FulfillmentStatus after, Long actor,
                        FulfillmentEventType event, String note) {
        record(fulfillmentId, before, after, actor, event, note, LocalDateTime.now());
    }

    void record(long fulfillmentId, FulfillmentStatus before, FulfillmentStatus after, Long actor,
                FulfillmentEventType event, String note, LocalDateTime now);

    default void notify(Long actor, long recipient, FulfillmentEventType event, String title,
                        RelatedType type, long id) {
        notify(actor, recipient, event.notificationType(), title, type, id);
    }

    void notify(Long actor, long recipient, NotificationType event, String title, RelatedType type, long id);

    static void owner(long actual, long expected) {
        if (actual != expected) {
            throw new BusinessException(ErrorCode.ACCESS_DENIED);
        }
    }

    static void require(boolean valid) {
        if (!valid) {
            throw new BusinessException(ErrorCode.TASK_STATE_CONFLICT);
        }
    }

    static void validate(boolean valid, String message) {
        if (!valid) {
            throw new BusinessException(ErrorCode.INVALID_REQUEST, message);
        }
    }
}
