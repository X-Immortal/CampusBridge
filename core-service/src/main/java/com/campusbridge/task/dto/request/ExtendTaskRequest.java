package com.campusbridge.task.dto.request;

import jakarta.validation.constraints.NotNull;
import java.time.LocalDateTime;

public record ExtendTaskRequest(@NotNull LocalDateTime deliveryDeadline) {
}
