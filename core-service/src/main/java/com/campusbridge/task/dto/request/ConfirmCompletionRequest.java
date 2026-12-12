package com.campusbridge.task.dto.request;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record ConfirmCompletionRequest(@NotNull @Positive Long fulfillmentId, @NotNull @Positive Long proofId) {
}
