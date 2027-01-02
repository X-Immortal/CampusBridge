package com.campusbridge.task.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.UUID;

public record CompletionReasonRequest(@NotNull UUID proofId,
                                      @NotBlank @Size(min = 1, max = 300) String reason) {
}
