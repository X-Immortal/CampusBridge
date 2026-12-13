package com.campusbridge.task.dto.request;

import com.campusbridge.task.enums.NegotiationKind;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDateTime;

public record ProposeNegotiationRequest(@NotNull NegotiationKind kind, @NotBlank @Size(max = 300) String reason,
                                        LocalDateTime proposedDeadline) {
    public ProposeNegotiationRequest {
        reason = reason == null ? null : reason.strip();
    }
}
