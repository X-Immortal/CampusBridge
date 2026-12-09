package com.campusbridge.core.governance.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import com.campusbridge.core.governance.enums.Severity;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

@Schema(description = "举报裁决的处罚等级及说明")
public record PunishReportRequest(
        @NotNull Severity severity,
        @NotBlank @Size(max = 500) String decisionNote,
        boolean disableAccount,
        @Min(1) @Max(3650) Integer disableDays) {
}
