package com.campusbridge.core.task.service;

import com.campusbridge.core.task.enums.TaskStatus;
import com.campusbridge.core.task.enums.TaskHistoryEventType;

import java.time.LocalDateTime;

public interface TaskHistoryService {
    boolean hasReminder(Long taskId, TaskHistoryEventType eventType, LocalDateTime activeSince,
            LocalDateTime createdBefore);

    void recordHistory(
            Long taskId,
            TaskStatus fromStatus,
            TaskStatus toStatus,
            Long operatorId,
            TaskHistoryEventType eventType,
            String note
    );

    void deleteByTaskId(Long taskId);
}
