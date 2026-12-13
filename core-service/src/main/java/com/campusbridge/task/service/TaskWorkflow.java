package com.campusbridge.task.service;

import com.campusbridge.common.enums.NotificationType;
import com.campusbridge.common.error.BusinessException;
import com.campusbridge.common.error.ErrorCode;
import com.campusbridge.common.spi.RelatedType;
import com.campusbridge.task.entity.FulfillmentNegotiation;
import com.campusbridge.task.entity.Task;
import com.campusbridge.task.entity.TaskFulfillment;
import com.campusbridge.task.enums.FulfillmentEventType;
import com.campusbridge.task.enums.FulfillmentStatus;
import com.campusbridge.task.enums.NegotiationExpiry;
import com.campusbridge.task.enums.TaskStatus;
import java.time.LocalDateTime;

public interface TaskWorkflow {
    Task lock(long id);

    TaskFulfillment current(Task task);

    void verified(long userId);

    boolean expireNegotiation(TaskFulfillment row, NegotiationExpiry reason, LocalDateTime now);

    void recordNegotiation(FulfillmentNegotiation negotiation, FulfillmentStatus after, Long actor,
                           FulfillmentEventType event, LocalDateTime now);

    void remindDelivery(Task task, TaskFulfillment row, LocalDateTime now);

    void save(Task task, TaskStatus expected);

    void save(TaskFulfillment fulfillment, FulfillmentStatus expected);

    default void record(long fulfillmentId, FulfillmentStatus before, FulfillmentStatus after, Long actor,
                        FulfillmentEventType event, String note) {
        record(fulfillmentId, before, after, actor, event, note, LocalDateTime.now());
    }

    void record(long fulfillmentId, FulfillmentStatus before, FulfillmentStatus after, Long actor,
                FulfillmentEventType event, String note, LocalDateTime now);

    default void notify(Task task, Long actor, long recipient, FulfillmentEventType event, String title,
                        RelatedType type, long id) {
        notify(task, actor, recipient, event.notificationType(), title, type, id);
    }

    void notify(Task task, Long actor, long recipient, NotificationType event, String title,
                RelatedType type, long id);

    static void owner(long actual, long expected) {
        if (actual != expected) {
            throw new BusinessException(ErrorCode.ACCESS_DENIED);
        }
    }

    static void requireBeforeCancellation(TaskFulfillment row, LocalDateTime now) {
        if (!now.isBefore(row.cancellationAt())) {
            throw new BusinessException(ErrorCode.TASK_STATE_CONFLICT, "交付逾期已满 7 天，系统正在取消任务");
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
