package com.campusbridge.task.dto.request;

import jakarta.validation.constraints.NotNull;
import java.util.UUID;

public record ConfirmCompletionRequest(@NotNull UUID proofId) {
}
