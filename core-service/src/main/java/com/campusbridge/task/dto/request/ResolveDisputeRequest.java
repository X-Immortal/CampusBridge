package com.campusbridge.task.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import com.campusbridge.task.enums.DisputeRuling;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

@Schema(description = "履约争议的裁决与理由")
public record ResolveDisputeRequest(@NotNull DisputeRuling ruling,
                                    @NotBlank @Size(min = 1, max = 500) String note,
                                    @Schema(description = "裁决者查看争议详情时的补证版本")
                                    @NotNull @PositiveOrZero Long evidenceVersion) {
}
