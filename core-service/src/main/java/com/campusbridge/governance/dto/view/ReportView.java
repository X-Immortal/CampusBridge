package com.campusbridge.governance.dto.view;

import com.campusbridge.common.spi.ReportTarget;
import com.campusbridge.governance.dto.ReportScope;
import com.campusbridge.governance.entity.ContentReport;
import com.campusbridge.governance.enums.ReportState;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

public record ReportView(Long id, Long reporterId, ReportTarget targetType, Long targetId, Long targetOwnerId,
                         String reason, String description, Map<String, Object> evidenceSnapshot,
                         List<Long> evidenceFileIds, ReportState status, Long moderationDecisionId,
                         LocalDateTime createdAt, LocalDateTime handledAt, ReportScope scope) {
    public static ReportView from(ContentReport row) {
        return from(row, null);
    }

    public static ReportView from(ContentReport row, ReportScope scope) {
        return new ReportView(row.getId(), row.getReporterId(), row.getTargetType(), row.getTargetId(),
                row.getTargetOwnerId(), row.getReason(), row.getDescription(), row.getEvidenceSnapshot(),
                row.getEvidenceFileIds(), row.getStatus(), row.getModerationDecisionId(), row.getCreatedAt(),
                row.getHandledAt(), scope);
    }
}
