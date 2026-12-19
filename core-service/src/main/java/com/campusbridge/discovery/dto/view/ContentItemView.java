package com.campusbridge.discovery.dto.view;

import com.campusbridge.common.enums.Campus;
import com.campusbridge.common.web.ApiPaths;
import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import com.campusbridge.discovery.enums.ContentItemStatus;
import com.campusbridge.discovery.enums.ContentItemType;
import com.campusbridge.task.enums.MatchingMode;
import com.campusbridge.task.enums.RewardType;
import com.campusbridge.task.enums.TaskCategory;

import java.time.LocalDateTime;
import java.util.List;

@Schema(description = "公开帖子或招募任务的摘要")
public record ContentItemView(
        ContentItemType itemType,
        Long sourceId,
        String title,
        String summary,
        Long authorId,
        String authorName,
        @Schema(description = "作者头像地址，未设置头像时为空") String authorAvatarUrl,
        @JsonInclude(JsonInclude.Include.NON_NULL)
        @Schema(description = "任务品类，仅任务条目返回") TaskCategory category,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) List<String> tags,
        ContentItemStatus status,
        LocalDateTime createdAt,
        LocalDateTime sortTime,
        @Schema(description = "任务截止时间，仅任务条目返回") LocalDateTime deadline,
        @Schema(description = "任务所在校区，仅任务条目返回") Campus campus,
        @Schema(description = "任务地点，仅任务条目返回") String location,
        String deliveryLocation,
        MatchingMode matchingMode,
        RewardType rewardType,
        @Schema(description = "线上支付报酬金额（元）") Integer rewardAmount,
        String rewardDescription,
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
    public record Row(ContentItemType itemType, Long sourceId, String title, String summary,
                      Long authorId, String authorName, Long avatarFileId, TaskCategory category,
                      List<String> tags, ContentItemStatus status,
                      LocalDateTime createdAt, LocalDateTime sortTime,
                      LocalDateTime deadline, Campus campus, String location,
                      String deliveryLocation, MatchingMode matchingMode,
                      RewardType rewardType, Integer rewardAmount, String rewardDescription,
                      Integer replyCount, Integer likeCount, Integer markCount,
                      Boolean viewerLiked, Boolean viewerMarked, Boolean viewerFollowsAuthor) {
        public ContentItemView toView(ApiPaths apiPaths, List<Long> imageFileIds) {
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
