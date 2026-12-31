package com.campusbridge.governance.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import org.jspecify.annotations.NullMarked;

@NullMarked
@Schema(description = "同一目标下待处理举报的数量和最大编号")
public record ReportScope(@NotNull @Positive Long reportCount, @NotNull @Positive Long latestReportId) {
}
