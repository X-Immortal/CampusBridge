package com.campusbridge.review.dto.view;

import com.campusbridge.common.web.ApiPaths;
import com.campusbridge.review.enums.RevieweeRole;
import java.time.LocalDateTime;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

public record PublicReviewView(UUID id, UUID taskId, String taskTitle, UUID reviewerId, String reviewerNickname,
                               @Nullable String reviewerAvatarUrl, boolean reviewerVerified, RevieweeRole revieweeRole,
                               int rating, @Nullable String comment, LocalDateTime createdAt) {

    public record Row(UUID id, UUID taskId, String taskTitle, UUID reviewerId, String reviewerNickname,
                      @Nullable UUID avatarFileId, boolean reviewerVerified, RevieweeRole revieweeRole,
                      int rating, @Nullable String comment, LocalDateTime createdAt) {
        public PublicReviewView toView(ApiPaths apiPaths) {
            return new PublicReviewView(id, taskId, taskTitle, reviewerId, reviewerNickname,
                    apiPaths.avatar(reviewerId, avatarFileId), reviewerVerified, revieweeRole, rating, comment,
                    createdAt);
        }
    }
}
