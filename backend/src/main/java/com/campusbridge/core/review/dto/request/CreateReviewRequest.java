package com.campusbridge.core.review.dto.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.Positive;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
public class CreateReviewRequest {
    @Positive
    private Long fulfillmentId;

    public CreateReviewRequest(Long revieweeId, Integer rating, String comment) {
        this.revieweeId = revieweeId;
        this.rating = rating;
        this.comment = comment;
    }

    @NotNull(message = "revieweeId is required")
    public Long revieweeId;

    @NotNull(message = "rating is required")
    @Min(value = 1, message = "rating must be between 1 and 5")
    @Max(value = 5, message = "rating must be between 1 and 5")
    public Integer rating;

    @Size(max = 500, message = "comment is too long")
    public String comment;
}
