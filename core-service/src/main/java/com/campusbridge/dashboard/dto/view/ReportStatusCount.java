package com.campusbridge.dashboard.dto.view;

import com.campusbridge.governance.enums.ReportState;

public record ReportStatusCount(ReportState code, Long count) {
}
