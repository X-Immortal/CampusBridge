package com.campusbridge.core.community.dto.view;

import com.campusbridge.core.community.entity.Post;
import com.campusbridge.core.community.enums.PostCategory;
import com.campusbridge.core.community.enums.PostStatus;
import java.time.LocalDateTime;

public record PostView(Long id, Long authorId, String authorName, PostCategory category,
                       String title, String content, PostStatus status, Integer replyCount,
                       Integer likeCount, Integer markCount, Long acceptedReplyId,
                       LocalDateTime createdAt, LocalDateTime updatedAt) {
    public static PostView from(Post entity) {
        if (entity == null) {
            return null;
        }
        return new PostView(entity.getId(), entity.getAuthorId(), null, entity.getCategory(),
                entity.getTitle(), entity.getContent(), entity.getStatus(), entity.getReplyCount(),
                entity.getLikeCount(), entity.getMarkCount(), entity.getAcceptedReplyId(),
                entity.getCreatedAt(), entity.getUpdatedAt());
    }
}
