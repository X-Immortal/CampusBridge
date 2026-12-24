package com.campusbridge.governance.dto.request;

import com.campusbridge.common.spi.ReportTarget;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record CreateReport(@NotNull ReportTarget targetType, @Positive long targetId,
                           @NotBlank @Size(min = 1, max = 100) String reason,
                           @NotBlank @Size(min = 1, max = 1000) String description) {
}
