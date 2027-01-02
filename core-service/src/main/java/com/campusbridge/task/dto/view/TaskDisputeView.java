package com.campusbridge.task.dto.view;

import com.campusbridge.task.entity.TaskDispute;
import com.campusbridge.task.enums.DisputeRuling;
import com.campusbridge.task.enums.DisputeStatus;
import com.campusbridge.task.enums.TaskRole;
import com.campusbridge.task.enums.TaskStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDateTime;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

@Schema(description = "履约争议。管理列表仅返回摘要，发起人、发起角色和原因均为 null")
public record TaskDisputeView(UUID id, UUID taskId, @Nullable UUID initiatorId,
        @Schema(enumAsRef = true) @Nullable TaskRole initiatorRole, @Nullable String reason,
        DisputeStatus status, @Schema(enumAsRef = true) @Nullable TaskStatus taskStatus,
        @Schema(enumAsRef = true) @Nullable DisputeRuling ruling, @Nullable String rulingNote,
        @Nullable UUID handlerId, LocalDateTime createdAt, @Nullable LocalDateTime handledAt) {
    public static @Nullable TaskDisputeView from(@Nullable TaskDispute row) {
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
