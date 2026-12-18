package com.campusbridge.governance.dto.request;

import com.campusbridge.governance.dto.ReportScope;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

@Schema(description = "驳回举报的范围与可选说明")
public record DismissReportRequest(
        @NotNull @Valid ReportScope scope,
        @Size(max = 500) String decisionNote) {
}
