package com.campusbridge.task.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

@Schema(description = "接单申请字段")
public record CreateTaskApplicationRequest(@NotNull @Positive Integer termsVersion,
                                           @NotBlank @Size(min = 1, max = 300) String message) {
}
