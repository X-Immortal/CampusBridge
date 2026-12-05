package com.campusbridge.core.review.dto.view;

import com.campusbridge.core.review.entity.Review;
import com.campusbridge.core.review.enums.RevieweeRole;
import java.time.LocalDateTime;

public record ReviewView(Long id, Long taskId, Long fulfillmentId, Long reviewerId, Long revieweeId,
        RevieweeRole revieweeRole, Integer rating, String comment, LocalDateTime createdAt) {
    public static ReviewView from(Review row) {
        return new ReviewView(row.getId(), row.getTaskId(), row.getFulfillmentId(), row.getReviewerId(),
                row.getRevieweeId(), row.getRevieweeRole(), row.getRating(), row.getComment(),
                row.getCreatedAt());
    }
}
