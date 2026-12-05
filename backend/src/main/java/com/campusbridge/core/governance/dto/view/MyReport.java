package com.campusbridge.core.governance.dto.view;

import com.campusbridge.core.common.spi.ReportTarget;
import com.campusbridge.core.governance.entity.ContentReport;
import com.campusbridge.core.governance.enums.ReportState;
import java.time.LocalDateTime;

public record MyReport(long id, ReportTarget targetType, long targetId, String reason, String description,
                       ReportState status, Long moderationDecisionId, LocalDateTime createdAt,
                       LocalDateTime handledAt) {
    public static MyReport from(ContentReport row) {
        return new MyReport(row.getId(), row.getTargetType(), row.getTargetId(), row.getReason(), row.getDescription(),
                row.getStatus(), row.getModerationDecisionId(), row.getCreatedAt(), row.getHandledAt());
    }
}
