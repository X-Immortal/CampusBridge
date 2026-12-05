package com.campusbridge.core.task.dto.request;

import com.campusbridge.core.task.enums.DisputeRuling;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record ResolveDisputeRequest(@NotNull DisputeRuling ruling,
                                    @NotBlank @Size(max = 500) String note) {
}
