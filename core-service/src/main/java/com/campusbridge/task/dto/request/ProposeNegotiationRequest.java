package com.campusbridge.task.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ProposeNegotiationRequest(@NotBlank @Size(min = 1, max = 300) String reason) {
    public ProposeNegotiationRequest {
        reason = reason == null ? null : reason.strip();
    }
}
