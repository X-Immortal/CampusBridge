package com.campusbridge.core.governance.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ReviewReason(@NotBlank @Size(max = 300) String reason) {
}
