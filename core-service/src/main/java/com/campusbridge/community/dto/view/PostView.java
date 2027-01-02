package com.campusbridge.community.dto.view;

import com.campusbridge.common.web.ApiPaths;
import com.campusbridge.community.enums.PostStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

@Schema(description = "帖子视图")
public record PostView(UUID id, UUID authorId, @Nullable String authorName, @Nullable String authorAvatarUrl,
                       List<String> tags, String title, String content, PostStatus status, Integer replyCount,
                       Integer likeCount, Integer markCount, @Nullable UUID pinnedReplyId,
                       @Schema(description = "首图地址，按图片顺序取第一张；无配图时为空")
                       @Nullable String coverUrl,
                       @Schema(description = "配图数量")
                       Integer imageCount,
                       LocalDateTime createdAt, LocalDateTime updatedAt,
                       @Nullable Boolean viewerLiked, @Nullable Boolean viewerMarked) {
    public PostView {
        tags = tags == null ? List.of() : tags.stream().sorted().toList();
    }

    public record Row(UUID id, UUID authorId, @Nullable String authorName, @Nullable UUID avatarFileId,
                      @Nullable List<String> tags, String title, String content, PostStatus status,
                      Integer replyCount, Integer likeCount, Integer markCount, @Nullable UUID pinnedReplyId,
                      @Nullable UUID coverFileId, @Nullable Integer imageCount, LocalDateTime createdAt,
                      LocalDateTime updatedAt, @Nullable Boolean viewerLiked, @Nullable Boolean viewerMarked) {
        public PostView toView(ApiPaths apiPaths) {
            return new PostView(id, authorId, authorName, apiPaths.avatar(authorId, avatarFileId), tags,
                    title, content, status, replyCount, likeCount, markCount, pinnedReplyId,
                    coverFileId == null ? null : apiPaths.postImage(id, coverFileId),
                    imageCount == null ? 0 : imageCount,
                    createdAt, updatedAt, viewerLiked, viewerMarked);
        }
    }
}
