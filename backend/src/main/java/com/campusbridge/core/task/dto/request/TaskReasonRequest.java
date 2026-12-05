package com.campusbridge.core.task.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record TaskReasonRequest(
        @NotBlank(message = "reason is required")
        @Size(max = 300, message = "reason is too long")
        String reason) {
}
