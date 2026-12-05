package com.campusbridge.core.governance.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Size;

@Schema(description = "驳回举报的可选说明")
public record DismissReportRequest(@Size(max = 500) String decisionNote) {
}
