package com.campusbridge.core.task.dto.view;

import com.campusbridge.core.task.entity.TaskDispute;
import com.campusbridge.core.task.enums.DisputeRuling;
import com.campusbridge.core.task.enums.DisputeStatus;
import com.campusbridge.core.task.enums.FulfillmentRole;
import java.time.LocalDateTime;

public record TaskDisputeView(Long id, Long taskId, Long fulfillmentId, Long initiatorId,
        FulfillmentRole initiatorRole, String reason, DisputeStatus status, DisputeRuling ruling,
        String rulingNote, Long handlerId, LocalDateTime createdAt, LocalDateTime handledAt) {
    public static TaskDisputeView from(TaskDispute row) {
        if (row == null) {
            return null;
        }
        return new TaskDisputeView(row.getId(), row.getTaskId(), row.getFulfillmentId(), row.getInitiatorId(),
                row.getInitiatorRole(), row.getReason(), row.getStatus(), row.getRuling(), row.getRulingNote(),
                row.getHandlerId(), row.getCreatedAt(), row.getHandledAt());
    }
}
