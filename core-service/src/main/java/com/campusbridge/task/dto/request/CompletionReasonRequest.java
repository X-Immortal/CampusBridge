package com.campusbridge.task.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record CompletionReasonRequest(@NotNull @Positive Long fulfillmentId, @NotNull @Positive Long proofId,
                                      @NotBlank @Size(max = 300) String reason) {
}
