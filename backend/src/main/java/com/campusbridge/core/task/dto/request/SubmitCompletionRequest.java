package com.campusbridge.core.task.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record SubmitCompletionRequest(@NotBlank @Size(max = 1000) String description) {
}
