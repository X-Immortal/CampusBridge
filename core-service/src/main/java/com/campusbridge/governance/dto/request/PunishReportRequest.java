package com.campusbridge.governance.dto.request;

import com.campusbridge.governance.dto.ReportScope;
import com.campusbridge.governance.enums.Severity;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.jspecify.annotations.Nullable;

@Schema(description = "举报裁决的处罚等级及说明")
public record PunishReportRequest(
        @NotNull @Valid ReportScope scope,
        @NotNull Severity severity,
        @NotBlank @Size(min = 1, max = 500) String decisionNote,
        @Schema(types = {"boolean", "null"}, defaultValue = "false", description = "省略或传入 null 时不封禁账号")
        boolean disableAccount,
        @Min(1) @Max(3650) @Nullable Integer disableDays) {
}
