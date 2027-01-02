package com.campusbridge.governance.dto.request;

import com.campusbridge.common.spi.ReportTarget;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.UUID;

public record CreateReport(
        @NotNull ReportTarget targetType,
        @NotNull UUID targetId,
        @NotBlank @Size(min = 1, max = 100) String reason,
        @NotBlank @Size(min = 1, max = 1000) String description) {
}
