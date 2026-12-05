package com.campusbridge.core.governance.dto.view;

import com.campusbridge.core.common.spi.ReportTarget;
import com.campusbridge.core.governance.entity.ModerationDecision;
import com.campusbridge.core.governance.enums.DecisionAction;
import com.campusbridge.core.governance.enums.Severity;
import java.time.LocalDateTime;

public record ReportDecisionView(Long id, ReportTarget targetType, Long targetId, DecisionAction action,
                                 Severity severity, Integer creditDeducted, Long targetUserId,
                                 Boolean accountDisabled, String decisionNote, LocalDateTime handledAt) {
    public static ReportDecisionView from(ModerationDecision row) {
        return new ReportDecisionView(row.getId(), row.getTargetType(), row.getTargetId(), row.getAction(),
                row.getSeverity(), row.getCreditDeducted(), row.getTargetUserId(), row.getAccountDisabled(),
                row.getDecisionNote(), row.getHandledAt());
    }
}
