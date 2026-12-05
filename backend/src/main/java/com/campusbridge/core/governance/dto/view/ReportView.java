package com.campusbridge.core.governance.dto.view;

import com.campusbridge.core.common.spi.ReportTarget;
import com.campusbridge.core.governance.entity.ContentReport;
import com.campusbridge.core.governance.enums.ReportState;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

public record ReportView(Long id, Long reporterId, ReportTarget targetType, Long targetId, Long targetOwnerId,
                         String reason, String description, Map<String, Object> evidenceSnapshot,
                         List<Long> evidenceFileIds, ReportState status, Long moderationDecisionId,
                         LocalDateTime createdAt, LocalDateTime handledAt) {
    public static ReportView from(ContentReport row) {
        return new ReportView(row.getId(), row.getReporterId(), row.getTargetType(), row.getTargetId(),
                row.getTargetOwnerId(), row.getReason(), row.getDescription(), row.getEvidenceSnapshot(),
                row.getEvidenceFileIds(), row.getStatus(), row.getModerationDecisionId(), row.getCreatedAt(),
                row.getHandledAt());
    }
}
