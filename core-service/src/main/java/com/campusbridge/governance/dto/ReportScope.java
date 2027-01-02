package com.campusbridge.governance.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.util.UUID;
import org.jspecify.annotations.NullMarked;

@NullMarked
@Schema(description = "同一目标下待处理举报的数量和最新举报 ID")
public record ReportScope(@NotNull @Positive Long reportCount, @NotNull UUID latestReportId) {
}
