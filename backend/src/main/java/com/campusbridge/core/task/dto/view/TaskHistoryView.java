package com.campusbridge.core.task.dto.view;

import com.campusbridge.core.task.entity.TaskHistory;
import com.campusbridge.core.task.enums.TaskHistoryEventType;
import java.time.LocalDateTime;

public record TaskHistoryView(Long id, Long taskId, Long fulfillmentId, String fromStatus, String toStatus,
        Long operatorId, TaskHistoryEventType eventType, String note, LocalDateTime createdAt) {
    public static TaskHistoryView from(TaskHistory row) {
        return new TaskHistoryView(row.getId(), row.getTaskId(), row.getFulfillmentId(), row.getFromStatus(),
                row.getToStatus(), row.getOperatorId(), row.getEventType(), row.getNote(), row.getCreatedAt());
    }
}
