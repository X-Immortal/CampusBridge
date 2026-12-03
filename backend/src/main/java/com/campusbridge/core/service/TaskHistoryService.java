package com.campusbridge.core.service;

import com.campusbridge.core.enums.TaskStatus;
import com.campusbridge.core.enums.TaskHistoryEventType;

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
