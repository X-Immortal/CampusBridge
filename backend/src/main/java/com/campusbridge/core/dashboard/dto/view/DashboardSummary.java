package com.campusbridge.core.dashboard.dto.view;

import java.time.LocalDateTime;

public record DashboardSummary(
        Long userTotal,
        Long verifiedUserTotal,
        Long taskTotal,
        Long activeTaskTotal,
        Long completedTaskTotal,
        Long postTotal,
        Long pendingVerificationTotal,
        Long pendingReportTotal,
        Long pendingContentReviewTotal,
        Long disputedTaskTotal,
        LocalDateTime updatedAt) {
}
