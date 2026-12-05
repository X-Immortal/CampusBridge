package com.campusbridge.core.governance.enums;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "举报的处理状态")
public enum ReportState {
    PENDING, DISMISSED, PUNISHED
}
