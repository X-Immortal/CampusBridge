package com.campusbridge.task.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record SubmitCompletionRequest(@NotBlank @Size(min = 1, max = 1000) String description) {
}
