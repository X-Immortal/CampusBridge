package com.campusbridge.core.review.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

@Schema(description = "已完成履约的评价字段")
public record CreateReviewRequest(
        @Positive Long fulfillmentId,
        @NotNull @Min(1) @Max(5) Integer rating,
        @Size(max = 500) String comment) {
}
