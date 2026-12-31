package com.campusbridge.review.dto.view;

import com.campusbridge.common.web.ApiPaths;
import com.campusbridge.review.enums.RevieweeRole;
import java.time.LocalDateTime;
import org.jspecify.annotations.Nullable;

public record PublicReviewView(long id, long taskId, String taskTitle, long reviewerId, String reviewerNickname,
                               @Nullable String reviewerAvatarUrl, boolean reviewerVerified, RevieweeRole revieweeRole,
                               int rating, @Nullable String comment, LocalDateTime createdAt) {

    public record Row(long id, long taskId, String taskTitle, long reviewerId, String reviewerNickname,
                      @Nullable Long avatarFileId, boolean reviewerVerified, RevieweeRole revieweeRole,
                      int rating, @Nullable String comment, LocalDateTime createdAt) {
        public PublicReviewView toView(ApiPaths apiPaths) {
            return new PublicReviewView(id, taskId, taskTitle, reviewerId, reviewerNickname,
                    apiPaths.avatar(reviewerId, avatarFileId), reviewerVerified, revieweeRole, rating, comment,
                    createdAt);
        }
    }
}
