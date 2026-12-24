package com.campusbridge.task.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record CompletionReasonRequest(@NotNull @Positive Long proofId,
                                      @NotBlank @Size(min = 1, max = 300) String reason) {
}
