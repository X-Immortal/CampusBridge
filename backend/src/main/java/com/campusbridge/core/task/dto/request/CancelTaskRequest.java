package com.campusbridge.core.task.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Size;

@Schema(description = "取消任务的可选说明")
public record CancelTaskRequest(@Size(max = 300) String reason) {
}
