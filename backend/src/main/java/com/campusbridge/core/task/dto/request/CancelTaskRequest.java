package com.campusbridge.core.task.dto.request;

import jakarta.validation.constraints.Size;

public record CancelTaskRequest(@Size(max = 300) String reason) {
}
