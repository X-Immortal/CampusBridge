package com.campusbridge.core.governance.dto.view;

import com.campusbridge.core.common.spi.ReportTarget;
import java.time.LocalDateTime;

public record ReportGroup(ReportTarget targetType, long targetId, long reportCount, long latestReportId,
                          LocalDateTime lastReportedAt) {
}
