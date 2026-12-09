package com.campusbridge.core.community.dto.view;

import com.campusbridge.core.common.ApiPaths;
import com.campusbridge.core.community.enums.ReplyStatus;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDateTime;
import java.util.List;

@Schema(description = "帖子回复")
public record ReplyView(Long id, Long postId, Long authorId, Long rootReplyId, Long parentReplyId,
                        String content, ReplyStatus status, Integer likeCount, LocalDateTime createdAt,
                        String authorName, String authorAvatarUrl, String parentAuthorName,
                        boolean likedByCurrentUser, long childCount, List<ReplyView> childPreview) {
    public ReplyView(Long id, Long postId, Long authorId, Long rootReplyId, Long parentReplyId,
                     String content, ReplyStatus status, Integer likeCount, LocalDateTime createdAt,
                     String authorName, String authorAvatarUrl, String parentAuthorName, boolean likedByCurrentUser) {
        this(id, postId, authorId, rootReplyId, parentReplyId, content, status, likeCount, createdAt,
                authorName, authorAvatarUrl, parentAuthorName, likedByCurrentUser, 0, List.of());
    }

    public record Row(Long id, Long postId, Long authorId, Long rootReplyId, Long parentReplyId,
                      String content, ReplyStatus status, Integer likeCount, LocalDateTime createdAt,
                      String authorName, Long avatarFileId, String parentAuthorName, boolean likedByCurrentUser) {
        public ReplyView toView(ApiPaths apiPaths) {
            return toView(apiPaths, 0, List.of());
        }

        public ReplyView toView(ApiPaths apiPaths, long childCount, List<ReplyView> childPreview) {
            return new ReplyView(id, postId, authorId, rootReplyId, parentReplyId, content, status, likeCount,
                    createdAt, authorName, apiPaths.avatar(authorId, avatarFileId), parentAuthorName,
                    likedByCurrentUser, childCount, childPreview);
        }
    }
}
