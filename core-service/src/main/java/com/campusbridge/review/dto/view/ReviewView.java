package com.campusbridge.review.dto.view;

import com.campusbridge.review.entity.Review;
import com.campusbridge.review.enums.RevieweeRole;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDateTime;

@Schema(description = "任务评价")
public record ReviewView(Long id, Long taskId, Long reviewerId, Long revieweeId,
        RevieweeRole revieweeRole, Integer rating, String comment, LocalDateTime createdAt) {
    public static ReviewView from(Review row) {
        return new ReviewView(row.getId(), row.getTaskId(), row.getReviewerId(),
                row.getRevieweeId(), row.getRevieweeRole(), row.getRating(), row.getComment(),
                row.getCreatedAt());
    }
}
