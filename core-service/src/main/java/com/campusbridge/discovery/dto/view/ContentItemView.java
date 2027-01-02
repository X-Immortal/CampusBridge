package com.campusbridge.discovery.dto.view;

import com.campusbridge.common.enums.Campus;
import com.campusbridge.common.web.ApiPaths;
import com.campusbridge.discovery.enums.ContentItemStatus;
import com.campusbridge.discovery.enums.ContentItemType;
import com.campusbridge.task.enums.MatchingMode;
import com.campusbridge.task.enums.RewardType;
import com.campusbridge.task.enums.TaskCategory;
import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

@Schema(description = "公开帖子或招募任务的摘要")
public record ContentItemView(
        ContentItemType itemType,
        UUID sourceId,
        String title,
        String summary,
        UUID authorId,
        @Nullable String authorName,
        @Schema(description = "作者头像地址，未设置时为 null") @Nullable String authorAvatarUrl,
        @JsonInclude(JsonInclude.Include.NON_NULL)
        @Schema(description = "任务品类，仅任务条目返回") @Nullable TaskCategory category,
        List<String> tags,
        ContentItemStatus status,
        LocalDateTime createdAt,
        @Nullable LocalDateTime sortTime,
        @Schema(description = "任务截止时间，帖子条目为 null") @Nullable LocalDateTime deadline,
        @Schema(description = "任务所在校区，帖子条目为 null", enumAsRef = true) @Nullable Campus campus,
        @Schema(description = "任务地点，帖子条目为 null") @Nullable String location,
        @Nullable String deliveryLocation,
        @Schema(enumAsRef = true) @Nullable MatchingMode matchingMode,
        @Schema(enumAsRef = true) @Nullable RewardType rewardType,
        @Schema(description = "线上支付报酬金额（元）") @Nullable Integer rewardAmount,
        @Nullable String rewardDescription,
        @Schema(description = "帖子配图地址，按发布顺序；任务条目为空") List<String> images,
        @Schema(description = "帖子配图数量") int imageCount,
        int replyCount,
        int likeCount,
        @Schema(description = "帖子收藏总数，任务条目为 0") int markCount,
        @Schema(description = "当前请求用户是否已点赞") boolean viewerLiked,
        @Schema(description = "当前请求用户是否已收藏") boolean viewerMarked,
        @Schema(description = "当前请求用户是否已关注作者，未登录时为 false") boolean viewerFollowsAuthor) {
    public ContentItemView {
        tags = tags == null ? List.of() : tags.stream().sorted().toList();
        images = images == null ? List.of() : images;
    }

    @Schema(description = "内容流查询行，配图由服务层批量装配")
    public record Row(ContentItemType itemType, UUID sourceId, String title, String summary, UUID authorId,
                      @Nullable String authorName, @Nullable UUID avatarFileId, @Nullable TaskCategory category,
                      @Nullable List<String> tags, ContentItemStatus status, LocalDateTime createdAt,
                      @Nullable LocalDateTime sortTime, @Nullable LocalDateTime deadline, @Nullable Campus campus,
                      @Nullable String location, @Nullable String deliveryLocation,
                      @Nullable MatchingMode matchingMode, @Nullable RewardType rewardType,
                      @Nullable Integer rewardAmount, @Nullable String rewardDescription,
                      @Nullable Integer replyCount, @Nullable Integer likeCount, @Nullable Integer markCount,
                      @Nullable Boolean viewerLiked, @Nullable Boolean viewerMarked,
                      @Nullable Boolean viewerFollowsAuthor) {
        public ContentItemView toView(ApiPaths apiPaths, @Nullable List<UUID> imageFileIds) {
            List<String> images = imageFileIds == null ? List.of()
                    : imageFileIds.stream().map(fileId -> apiPaths.postImage(sourceId, fileId)).toList();
            return new ContentItemView(itemType, sourceId, title, summary, authorId, authorName,
                    apiPaths.avatar(authorId, avatarFileId),
                    category, tags, status, createdAt, sortTime, deadline, campus, location,
                    deliveryLocation, matchingMode,
                    rewardType, rewardAmount, rewardDescription, images, images.size(),
                    replyCount == null ? 0 : replyCount,
                    likeCount == null ? 0 : likeCount,
                    markCount == null ? 0 : markCount,
                    Boolean.TRUE.equals(viewerLiked), Boolean.TRUE.equals(viewerMarked),
                    Boolean.TRUE.equals(viewerFollowsAuthor));
        }
    }
}
