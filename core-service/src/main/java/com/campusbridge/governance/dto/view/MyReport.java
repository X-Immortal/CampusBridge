package com.campusbridge.governance.dto.view;

import com.campusbridge.common.spi.ReportTarget;
import com.campusbridge.governance.entity.ContentReport;
import com.campusbridge.governance.enums.ReportState;
import java.time.LocalDateTime;

public record MyReport(long id, ReportTarget targetType, long targetId, String targetSummary,
                       String reason, String description,
                       ReportState status, Long moderationDecisionId, LocalDateTime createdAt,
                       LocalDateTime handledAt) {
    /** 后台聚合列表按最近一条举报回填同一口径的摘要。 */
    public static String summarizeOf(ContentReport row) {
        return ReportTargetSummary.of(row);
    }

    public static MyReport from(ContentReport row) {
        return new MyReport(row.getId(), row.getTargetType(), row.getTargetId(), ReportTargetSummary.of(row),
                row.getReason(), row.getDescription(),
                row.getStatus(), row.getModerationDecisionId(), row.getCreatedAt(), row.getHandledAt());
    }
}
