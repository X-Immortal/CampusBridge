package com.campusbridge.task.service;

import com.campusbridge.common.enums.NotificationType;
import com.campusbridge.common.error.BusinessException;
import com.campusbridge.common.error.ErrorCode;
import com.campusbridge.task.entity.Task;
import com.campusbridge.task.entity.TaskApplication;
import com.campusbridge.task.enums.CancellationReason;
import com.campusbridge.task.enums.NegotiationExpiry;
import com.campusbridge.task.enums.TaskEventType;
import com.campusbridge.task.enums.TaskStatus;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

public interface TaskWorkflow {
    Task lock(UUID id);

    void recruitmentTime(Task task, LocalDateTime now);
    void cancel(Task task, UUID actor, CancellationReason reason, LocalDateTime now);
    void complete(Task task, UUID actor, TaskEventType event, LocalDateTime now, UUID proofId);
    void cancelApplications(Task task, List<TaskApplication> rows, LocalDateTime now);
    boolean expireNegotiation(Task task, NegotiationExpiry reason, LocalDateTime now,
                                     UUID actor, UUID expectedId);
    boolean remindDelivery(Task task, LocalDateTime now);
    void save(Task task, TaskStatus expected);

    default void record(Task task, TaskStatus before, UUID actor, TaskEventType event, String note,
                        LocalDateTime now) {
        record(task, before, actor, event, note, now, null, null);
    }

    void record(Task task, TaskStatus before, UUID actor, TaskEventType event, String note, LocalDateTime now,
                UUID negotiationId, LocalDateTime originalDeadline);

    void notify(Task task, UUID actor, UUID recipient, NotificationType event, String title, UUID detailId);

    void disputeNotice(Task task, UUID actor, UUID recipient, NotificationType type, String title, UUID disputeId);

    static void owner(UUID actual, UUID expected) {
        if (!actual.equals(expected)) {
            throw new BusinessException(ErrorCode.ACCESS_DENIED);
        }
    }

    static void requireBeforeCancellation(Task row, LocalDateTime now) {
        if (!now.isBefore(row.cancellationAt())) {
            throw new BusinessException(ErrorCode.TASK_STATE_CONFLICT, "交付逾期已满 24 小时，系统正在取消任务");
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
