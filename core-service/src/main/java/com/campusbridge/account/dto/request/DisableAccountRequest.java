package com.campusbridge.account.dto.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;

public record DisableAccountRequest(@Min(1) @Max(3650) Integer days, @Size(max = 200) String reason) {
}
