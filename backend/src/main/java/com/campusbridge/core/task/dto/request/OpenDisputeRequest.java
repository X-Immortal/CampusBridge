package com.campusbridge.core.task.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record OpenDisputeRequest(@NotBlank @Size(max = 500) String reason) {
}
