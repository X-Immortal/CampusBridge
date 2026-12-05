package com.campusbridge.core.review.dto.view;

import com.campusbridge.core.review.enums.RevieweeRole;
import java.time.LocalDateTime;

public record PublicReviewView(long id, long taskId, String taskTitle, long reviewerId, String reviewerNickname,
                               String reviewerAvatarUrl, boolean reviewerVerified, RevieweeRole revieweeRole,
                               int rating, String comment, LocalDateTime createdAt) {
}
