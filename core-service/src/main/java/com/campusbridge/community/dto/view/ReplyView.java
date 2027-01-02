package com.campusbridge.community.dto.view;

import com.campusbridge.common.web.ApiPaths;
import com.campusbridge.community.enums.ReplyStatus;
import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

@Schema(description = "帖子回复")
public record ReplyView(UUID id, UUID postId, UUID authorId, @Nullable UUID rootReplyId,
                        @Nullable UUID parentReplyId, String content, ReplyStatus status, Integer likeCount,
                        LocalDateTime createdAt, @Nullable String authorName, @Nullable String authorAvatarUrl,
                        @Nullable String parentAuthorName, boolean likedByCurrentUser, long childCount,
                        List<ReplyView> childPreview,
                        @JsonInclude(JsonInclude.Include.NON_NULL)
                        @Schema(description = "我的回复中直接引用的可见评论摘要", maxLength = 160)
                        @Nullable String parentContentPreview) {
    public ReplyView(UUID id, UUID postId, UUID authorId, @Nullable UUID rootReplyId, @Nullable UUID parentReplyId,
                     String content, ReplyStatus status, Integer likeCount, LocalDateTime createdAt,
                     @Nullable String authorName, @Nullable String authorAvatarUrl,
                     @Nullable String parentAuthorName, boolean likedByCurrentUser) {
        this(id, postId, authorId, rootReplyId, parentReplyId, content, status, likeCount, createdAt,
                authorName, authorAvatarUrl, parentAuthorName, likedByCurrentUser, 0, List.of(), null);
    }

    public record Row(UUID id, UUID postId, UUID authorId, @Nullable UUID rootReplyId, @Nullable UUID parentReplyId,
                      String content, ReplyStatus status, Integer likeCount, LocalDateTime createdAt,
                      @Nullable String authorName, @Nullable UUID avatarFileId, @Nullable String parentAuthorName,
                      boolean likedByCurrentUser, @Nullable String parentContentPreview) {
        public ReplyView toView(ApiPaths apiPaths) {
            return toView(apiPaths, 0, List.of());
        }

        public ReplyView toView(ApiPaths apiPaths, long childCount, List<ReplyView> childPreview) {
            return new ReplyView(id, postId, authorId, rootReplyId, parentReplyId, content, status, likeCount,
                    createdAt, authorName, apiPaths.avatar(authorId, avatarFileId), parentAuthorName,
                    likedByCurrentUser, childCount, childPreview, parentContentPreview);
        }
    }
}
