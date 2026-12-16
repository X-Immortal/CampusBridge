package com.campusbridge.task.dto.view;

import com.campusbridge.task.entity.TaskDispute;
import com.campusbridge.task.enums.DisputeRuling;
import com.campusbridge.task.enums.DisputeStatus;
import com.campusbridge.task.enums.TaskRole;
import com.campusbridge.task.enums.TaskStatus;
import java.time.LocalDateTime;

public record TaskDisputeView(Long id, Long taskId, Long initiatorId,
        TaskRole initiatorRole, String reason, DisputeStatus status, TaskStatus taskStatus, DisputeRuling ruling,
        String rulingNote, Long handlerId, LocalDateTime createdAt, LocalDateTime handledAt) {
    public static TaskDisputeView from(TaskDispute row) {
        if (row == null) {
            return null;
        }
        return new TaskDisputeView(row.getId(), row.getTaskId(), row.getInitiatorId(),
                row.getInitiatorRole(), row.getReason(), row.getStatus(),
                row.getRuling() != null ? row.getRuling().getTerminalStatus()
                        : row.getStatus() == DisputeStatus.OPEN ? TaskStatus.DISPUTED : null,
                row.getRuling(), row.getRulingNote(),
                row.getHandlerId(), row.getCreatedAt(), row.getHandledAt());
    }
}
