package com.campusbridge.governance.dto.view;

import com.campusbridge.common.spi.ReportTarget;
import com.campusbridge.governance.entity.ModerationDecision;
import com.campusbridge.governance.enums.DecisionAction;
import com.campusbridge.governance.enums.Severity;
import java.time.LocalDateTime;

public record ModerationDecisionView(Long id, ReportTarget targetType, Long targetId, Long handlerId,
                                     DecisionAction action, Severity severity, Integer creditDeducted,
                                     Long targetUserId, Boolean accountDisabled, String decisionNote,
                                     LocalDateTime handledAt) {
    public static ModerationDecisionView from(ModerationDecision row) {
        return new ModerationDecisionView(row.getId(), row.getTargetType(), row.getTargetId(), row.getHandlerId(),
                row.getAction(), row.getSeverity(), row.getCreditDeducted(), row.getTargetUserId(),
                row.getAccountDisabled(), row.getDecisionNote(), row.getHandledAt());
    }
}
