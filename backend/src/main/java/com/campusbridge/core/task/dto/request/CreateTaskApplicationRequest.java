package com.campusbridge.core.task.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@Schema(description = "接单申请字段")
public record CreateTaskApplicationRequest(@NotBlank @Size(max = 300) String message) {
}
