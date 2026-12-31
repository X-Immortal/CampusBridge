package com.campusbridge.governance.dto.view;

import com.campusbridge.common.spi.ReportTarget;
import com.campusbridge.governance.entity.ModerationDecision;
import com.campusbridge.governance.enums.DecisionAction;
import com.campusbridge.governance.enums.Severity;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDateTime;
import org.jspecify.annotations.Nullable;

public record ModerationDecisionView(Long id, ReportTarget targetType, Long targetId, Long handlerId,
                                     DecisionAction action, @Schema(enumAsRef = true) @Nullable Severity severity,
                                     @Nullable Long targetUserId, Boolean accountDisabled, String decisionNote,
                                     LocalDateTime handledAt) {
    public static ModerationDecisionView from(ModerationDecision row) {
        return new ModerationDecisionView(row.getId(), row.getTargetType(), row.getTargetId(), row.getHandlerId(),
                row.getAction(), row.getSeverity(),  row.getTargetUserId(),
                row.getAccountDisabled(), row.getDecisionNote(), row.getHandledAt());
    }
}
