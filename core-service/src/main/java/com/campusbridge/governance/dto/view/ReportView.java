package com.campusbridge.governance.dto.view;

import com.campusbridge.common.spi.ReportTarget;
import com.campusbridge.governance.dto.ReportScope;
import com.campusbridge.governance.entity.ContentReport;
import com.campusbridge.governance.enums.ReportState;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

public record ReportView(UUID id, UUID reporterId, ReportTarget targetType, UUID targetId, @Nullable UUID targetOwnerId,
                         String reason, @Nullable String description,
                         Map<String, @Nullable Object> evidenceSnapshot,
                         @Nullable List<UUID> evidenceFileIds, ReportState status, @Nullable UUID moderationDecisionId,
                         LocalDateTime createdAt, @Nullable LocalDateTime handledAt, @Nullable ReportScope scope) {
    public static ReportView from(ContentReport row) {
        return from(row, null);
    }

    public static ReportView from(ContentReport row, @Nullable ReportScope scope) {
        return new ReportView(row.getId(), row.getReporterId(), row.getTargetType(), row.getTargetId(),
                row.getTargetOwnerId(), row.getReason(), row.getDescription(), row.getEvidenceSnapshot(),
                row.getEvidenceFileIds(), row.getStatus(), row.getModerationDecisionId(), row.getCreatedAt(),
                row.getHandledAt(), scope);
    }
}
