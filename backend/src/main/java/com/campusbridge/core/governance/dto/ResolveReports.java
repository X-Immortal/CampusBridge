package com.campusbridge.core.governance.dto;

import com.campusbridge.core.governance.enums.DecisionAction;
import com.campusbridge.core.governance.enums.Severity;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record ResolveReports(@NotNull DecisionAction action, Severity severity,
                             boolean disableAccount, @Size(max = 500) String decisionNote) {
}
