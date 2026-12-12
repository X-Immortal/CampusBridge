package com.campusbridge.community.dto.view;

import com.campusbridge.common.web.ApiPaths;
import io.swagger.v3.oas.annotations.media.Schema;
import com.campusbridge.community.enums.PostStatus;
import java.time.LocalDateTime;
import java.util.List;

@Schema(description = "帖子视图")
public record PostView(Long id, Long authorId, String authorName, String authorAvatarUrl,
                       @Schema(requiredMode = Schema.RequiredMode.REQUIRED) List<String> tags,
                       String title, String content, PostStatus status, Integer replyCount,
                       Integer likeCount, Integer markCount, Long pinnedReplyId,
                       @Schema(description = "首图地址，按图片顺序取第一张；无配图时为空")
                       String coverUrl,
                       @Schema(description = "配图数量")
                       Integer imageCount,
                       LocalDateTime createdAt, LocalDateTime updatedAt,
                       Boolean viewerLiked, Boolean viewerMarked) {
    public PostView {
        tags = tags == null ? List.of() : tags.stream().sorted().toList();
    }

    public record Row(Long id, Long authorId, String authorName, Long avatarFileId, List<String> tags,
                      String title, String content, PostStatus status, Integer replyCount, Integer likeCount,
                      Integer markCount, Long pinnedReplyId, Long coverFileId, Integer imageCount,
                      LocalDateTime createdAt, LocalDateTime updatedAt,
                      Boolean viewerLiked, Boolean viewerMarked) {
        public PostView toView(ApiPaths apiPaths) {
            return new PostView(id, authorId, authorName, apiPaths.avatar(authorId, avatarFileId), tags,
                    title, content, status, replyCount, likeCount, markCount, pinnedReplyId,
                    coverFileId == null ? null : apiPaths.postImage(id, coverFileId),
                    imageCount == null ? 0 : imageCount,
                    createdAt, updatedAt, viewerLiked, viewerMarked);
        }
    }
}
