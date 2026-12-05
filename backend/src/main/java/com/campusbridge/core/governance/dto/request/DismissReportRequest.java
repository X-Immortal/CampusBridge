package com.campusbridge.core.governance.dto.request;

import jakarta.validation.constraints.Size;

public record DismissReportRequest(@Size(max = 500) String decisionNote) {
}
