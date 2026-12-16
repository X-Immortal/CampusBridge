package com.campusbridge.task.dto.view;

import com.campusbridge.task.entity.TaskHistory;
import com.campusbridge.task.enums.TaskEventType;
import com.campusbridge.task.enums.TaskStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDateTime;

@Schema(description = "任务的状态流转记录")
public record TaskHistoryView(Long id, Long taskId,
        @Schema(description = "首次发布时为空") TaskStatus fromStatus,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) TaskStatus toStatus,
        Long operatorId,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) TaskEventType eventType,
        @Schema(types = {"string", "null"}, maxLength = 500) String note, LocalDateTime createdAt,
        Long negotiationId, LocalDateTime originalDeadline, LocalDateTime newDeadline) {
    public static TaskHistoryView from(TaskHistory row) {
        return new TaskHistoryView(row.getId(), row.getTaskId(), row.getFromStatus(),
                row.getToStatus(), row.getOperatorId(), row.getEventType(), row.getNote(), row.getCreatedAt(),
                row.getNegotiationId(), row.getOriginalDeadline(), row.getNewDeadline());
    }
}
