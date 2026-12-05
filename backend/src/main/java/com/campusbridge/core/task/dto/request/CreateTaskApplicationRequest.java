package com.campusbridge.core.task.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateTaskApplicationRequest(@NotBlank @Size(max = 300) String message) {
}
