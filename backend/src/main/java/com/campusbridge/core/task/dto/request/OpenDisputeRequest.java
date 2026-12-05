package com.campusbridge.core.task.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@Schema(description = "发起履约争议的原因")
public record OpenDisputeRequest(@NotBlank @Size(max = 500) String reason) {
}
