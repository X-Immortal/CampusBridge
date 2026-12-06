package com.campusbridge.core.task.dto.view;

import io.swagger.v3.oas.annotations.media.Schema;
import com.campusbridge.core.task.entity.TaskHistory;
import com.campusbridge.core.task.enums.TaskHistoryEventType;
import java.time.LocalDateTime;

@Schema(description = "任务或履约的状态流转记录")
public record TaskHistoryView(Long id, Long taskId, Long fulfillmentId, String fromStatus, String toStatus,
        Long operatorId,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) TaskHistoryEventType eventType,
        @Schema(types = {"string", "null"}, maxLength = 500) String note, LocalDateTime createdAt) {
    public static TaskHistoryView from(TaskHistory row) {
        return new TaskHistoryView(row.getId(), row.getTaskId(), row.getFulfillmentId(), row.getFromStatus(),
                row.getToStatus(), row.getOperatorId(), row.getEventType(), row.getNote(), row.getCreatedAt());
    }
}
