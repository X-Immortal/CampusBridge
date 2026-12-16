package com.campusbridge.task.dto.request;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record TaskVersionRequest(@NotNull @Positive Integer termsVersion) {
}
