package com.campusbridge.core.task.dto.request;

import jakarta.validation.constraints.Future;
import java.time.LocalDateTime;

public record ResendTaskRequest(@Future LocalDateTime deadline) {
}
