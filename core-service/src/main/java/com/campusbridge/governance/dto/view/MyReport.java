package com.campusbridge.governance.dto.view;

import com.campusbridge.common.spi.ReportTarget;
import com.campusbridge.governance.entity.ContentReport;
import com.campusbridge.governance.enums.ReportState;
import java.time.LocalDateTime;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

public record MyReport(UUID id, ReportTarget targetType, UUID targetId, @Nullable String targetSummary,
                       String reason, @Nullable String description,
                       ReportState status, @Nullable UUID moderationDecisionId, LocalDateTime createdAt,
                       @Nullable LocalDateTime handledAt) {
    public static MyReport from(ContentReport row) {
        return new MyReport(row.getId(), row.getTargetType(), row.getTargetId(), ReportTargetSummary.of(row),
                row.getReason(), row.getDescription(),
                row.getStatus(), row.getModerationDecisionId(), row.getCreatedAt(), row.getHandledAt());
    }
}
