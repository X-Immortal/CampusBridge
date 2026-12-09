package com.campusbridge.core.community.dto.view;

import com.campusbridge.core.common.ApiPaths;
import io.swagger.v3.oas.annotations.media.Schema;
import com.campusbridge.core.community.enums.PostStatus;
import java.time.LocalDateTime;
import java.util.List;

@Schema(description = "帖子视图")
public record PostView(Long id, Long authorId, String authorName, String authorAvatarUrl,
                       @Schema(requiredMode = Schema.RequiredMode.REQUIRED) List<String> tags,
                       String title, String content, PostStatus status, Integer replyCount,
                       Integer likeCount, Integer markCount, Long pinnedReplyId,
                       LocalDateTime createdAt, LocalDateTime updatedAt) {
    public PostView {
        tags = tags == null ? List.of() : tags.stream().sorted().toList();
    }

    public record Row(Long id, Long authorId, String authorName, Long avatarFileId, List<String> tags,
                      String title, String content, PostStatus status, Integer replyCount, Integer likeCount,
                      Integer markCount, Long pinnedReplyId, LocalDateTime createdAt, LocalDateTime updatedAt) {
        public PostView toView(ApiPaths apiPaths) {
            return new PostView(id, authorId, authorName, apiPaths.avatar(authorId, avatarFileId), tags,
                    title, content, status, replyCount, likeCount, markCount, pinnedReplyId, createdAt, updatedAt);
        }
    }
}
