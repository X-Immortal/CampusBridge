package com.campusbridge.core.review.dto.view;

import com.campusbridge.core.common.ApiPaths;
import com.campusbridge.core.review.enums.RevieweeRole;
import java.time.LocalDateTime;

public record PublicReviewView(long id, long taskId, String taskTitle, long reviewerId, String reviewerNickname,
                               String reviewerAvatarUrl, boolean reviewerVerified, RevieweeRole revieweeRole,
                               int rating, String comment, LocalDateTime createdAt) {

    public record Row(long id, long taskId, String taskTitle, long reviewerId, String reviewerNickname,
                      Long avatarFileId, boolean reviewerVerified, RevieweeRole revieweeRole,
                      int rating, String comment, LocalDateTime createdAt) {
        public PublicReviewView toView(ApiPaths apiPaths) {
            return new PublicReviewView(id, taskId, taskTitle, reviewerId, reviewerNickname,
                    apiPaths.avatar(reviewerId, avatarFileId), reviewerVerified, revieweeRole, rating, comment,
                    createdAt);
        }
    }
}
