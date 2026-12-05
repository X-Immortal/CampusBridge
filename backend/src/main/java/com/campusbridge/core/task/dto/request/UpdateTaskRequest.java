package com.campusbridge.core.task.dto.request;

import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDateTime;

public record UpdateTaskRequest(
        @NotBlank @Size(max = 100) String title,
        @NotBlank @Size(max = 2000) String description,
        @NotBlank @Size(max = 50) String campus,
        @NotBlank @Size(max = 120) String location,
        @Size(max = 120) String deliveryLocation,
        @Size(max = 300) String routeHint,
        @NotNull @Future LocalDateTime deadline,
        @Size(max = 200) String rewardDescription,
        @NotBlank @Size(max = 500) String completionStandard,
        @NotNull Boolean requiresProof) {
}
