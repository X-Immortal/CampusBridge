package com.campusbridge.core.community.dto.view;

import com.campusbridge.core.community.enums.ReplyStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import org.apache.ibatis.annotations.AutomapConstructor;

import java.time.LocalDateTime;
import java.util.List;

@Schema(description = "帖子回复")
public record ReplyView(Long id, Long postId, Long authorId, Long rootReplyId, Long parentReplyId,
                        String content, ReplyStatus status, Integer likeCount, LocalDateTime createdAt,
                        String authorName, String authorAvatarUrl, String parentAuthorName,
                        boolean likedByCurrentUser, long childCount, List<ReplyView> childPreview) {
    @AutomapConstructor
    public ReplyView(Long id, Long postId, Long authorId, Long rootReplyId, Long parentReplyId,
                     String content, ReplyStatus status, Integer likeCount, LocalDateTime createdAt,
                     String authorName, String authorAvatarUrl, String parentAuthorName, boolean likedByCurrentUser) {
        this(id, postId, authorId, rootReplyId, parentReplyId, content, status, likeCount, createdAt,
                authorName, authorAvatarUrl, parentAuthorName, likedByCurrentUser, 0, List.of());
    }

    public ReplyView withChildren(long count, List<ReplyView> preview) {
        return new ReplyView(id, postId, authorId, rootReplyId, parentReplyId, content, status, likeCount, createdAt,
                authorName, authorAvatarUrl, parentAuthorName, likedByCurrentUser, count, preview);
    }
}
