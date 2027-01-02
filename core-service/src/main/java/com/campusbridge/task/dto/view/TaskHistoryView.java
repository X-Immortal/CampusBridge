package com.campusbridge.task.dto.view;

import com.campusbridge.task.entity.TaskHistory;
import com.campusbridge.task.enums.TaskEventType;
import com.campusbridge.task.enums.TaskStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDateTime;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

@Schema(description = "任务的状态流转记录")
public record TaskHistoryView(UUID id, UUID taskId,
        @Schema(description = "首次发布时为空", enumAsRef = true) @Nullable TaskStatus fromStatus,
        TaskStatus toStatus, @Nullable UUID operatorId, TaskEventType eventType,
        @Schema(maxLength = 500) @Nullable String note, LocalDateTime createdAt,
        @Nullable UUID negotiationId, @Nullable LocalDateTime originalDeadline, @Nullable LocalDateTime newDeadline) {
    public static TaskHistoryView from(TaskHistory row) {
        return new TaskHistoryView(row.getId(), row.getTaskId(), row.getFromStatus(),
                row.getToStatus(), row.getOperatorId(), row.getEventType(), row.getNote(), row.getCreatedAt(),
                row.getNegotiationId(), row.getOriginalDeadline(), row.getNewDeadline());
    }
}
