package com.campusbridge.task.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@Schema(description = "补充举证的文字说明")
public record DisputeEvidenceRequest(@NotBlank @Size(min = 1, max = 300) String note) {
}
