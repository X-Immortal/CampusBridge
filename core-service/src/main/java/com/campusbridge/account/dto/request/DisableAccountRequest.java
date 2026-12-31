package com.campusbridge.account.dto.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import org.jspecify.annotations.Nullable;

public record DisableAccountRequest(
        @Min(1) @Max(3650) @Nullable Integer days,
        @Size(max = 200) @Nullable String reason) {
}
