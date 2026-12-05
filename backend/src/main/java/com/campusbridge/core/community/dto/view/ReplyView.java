package com.campusbridge.core.community.dto.view;

import io.swagger.v3.oas.annotations.media.Schema;
import com.campusbridge.core.community.entity.Reply;
import com.campusbridge.core.community.enums.ReplyStatus;
import java.time.LocalDateTime;

@Schema(description = "帖子回复")
public record ReplyView(Long id, Long postId, Long authorId, Long parentReplyId, String content,
                        ReplyStatus status, Integer likeCount, LocalDateTime createdAt, String authorName) {
    public static ReplyView from(Reply entity) {
        if (entity == null) {
            return null;
        }
        return new ReplyView(entity.getId(), entity.getPostId(), entity.getAuthorId(), entity.getParentReplyId(),
                entity.getContent(), entity.getStatus(), entity.getLikeCount(), entity.getCreatedAt(), null);
    }
}
