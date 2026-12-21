package com.campusbridge.governance.dto.view;

import com.campusbridge.common.spi.ReportTarget;
import com.campusbridge.governance.entity.ContentReport;
import com.campusbridge.governance.entity.ModerationDecision;
import com.campusbridge.governance.enums.DecisionAction;
import com.campusbridge.governance.enums.Severity;
import java.time.LocalDateTime;

public record ReportDecisionView(Long id, ReportTarget targetType, Long targetId, String targetSummary,
                                 DecisionAction action, Severity severity, Long targetUserId,
                                 Boolean accountDisabled, String decisionNote, LocalDateTime handledAt) {
    public static ReportDecisionView from(ContentReport report, ModerationDecision row) {
        return new ReportDecisionView(row.getId(), row.getTargetType(), row.getTargetId(),
                ReportTargetSummary.of(report),
                row.getAction(), row.getSeverity(), row.getTargetUserId(), row.getAccountDisabled(),
                row.getDecisionNote(), row.getHandledAt());
    }
}
