package com.campusbridge.core.governance.dto.request;

import com.campusbridge.core.governance.enums.Severity;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record PunishReportRequest(
        @NotNull Severity severity,
        @NotBlank @Size(max = 500) String decisionNote,
        boolean disableAccount) {
}
