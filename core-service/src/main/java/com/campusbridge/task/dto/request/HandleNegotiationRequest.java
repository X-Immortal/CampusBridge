package com.campusbridge.task.dto.request;

import com.campusbridge.task.enums.NegotiationAction;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.jspecify.annotations.Nullable;

public record HandleNegotiationRequest(
        @NotNull NegotiationAction action,
        @Size(max = 300) @Nullable String rejectionReason) {
    public HandleNegotiationRequest {
        rejectionReason = rejectionReason == null || rejectionReason.isBlank() ? null : rejectionReason.strip();
    }
}
