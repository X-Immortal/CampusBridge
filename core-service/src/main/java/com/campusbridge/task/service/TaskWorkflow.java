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

public interface TaskWorkflow {
    Task lock(long id);

    void recruitmentTime(Task task, LocalDateTime now);
    void cancel(Task task, Long actor, CancellationReason reason, LocalDateTime now);
    void complete(Task task, Long actor, TaskEventType event, LocalDateTime now, Long proofId);
    void cancelApplications(Task task, List<TaskApplication> rows, LocalDateTime now);
    boolean expireNegotiation(Task task, NegotiationExpiry reason, LocalDateTime now,
                                     Long actor, Long expectedId);
    boolean remindDelivery(Task task, LocalDateTime now);
    void save(Task task, TaskStatus expected);

    default void record(Task task, TaskStatus before, Long actor, TaskEventType event, String note,
                        LocalDateTime now) {
        record(task, before, actor, event, note, now, null, null);
    }

    void record(Task task, TaskStatus before, Long actor, TaskEventType event, String note, LocalDateTime now,
                Long negotiationId, LocalDateTime originalDeadline);

    void notify(Task task, Long actor, long recipient, NotificationType event, String title, Long detailId);

    void disputeNotice(Task task, Long actor, long recipient, NotificationType type, String title, long disputeId);

    static void owner(long actual, long expected) {
        if (actual != expected) {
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
