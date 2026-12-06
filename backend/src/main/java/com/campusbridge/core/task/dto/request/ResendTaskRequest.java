package com.campusbridge.core.task.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDateTime;

@Schema(description = "复制重发所需的招募截止时间")
public record ResendTaskRequest(
        @Schema(description = "新的招募截止时间，须晚于当前时间")
        @NotNull @Future LocalDateTime deadline) {
}
