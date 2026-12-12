package com.campusbridge.discovery.dto.query;

import io.swagger.v3.oas.annotations.media.Schema;
import com.campusbridge.common.page.PageQuery;
import com.campusbridge.discovery.enums.ContentItemType;
import com.campusbridge.discovery.enums.ContentSort;
import com.campusbridge.task.enums.RewardType;
import com.campusbridge.task.enums.TaskCategory;
import java.util.Set;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Schema(description = "公开内容流的筛选与分页条件")
public class ContentQuery extends PageQuery {
    private String keyword;
    @Schema(description = "按完整话题标签筛选，仅匹配帖子")
    private String tag;
    private Set<ContentItemType> itemTypes;
    @Schema(description = "只看已关注用户发布的内容，需要登录")
    private Boolean followingOnly = false;
    @Schema(description = "按任务品类筛选；设置后只返回任务条目")
    private TaskCategory category;
    @Schema(description = "按任务所在校区筛选；设置后只返回任务条目")
    @Size(max = 50)
    private String campus;
    @Schema(description = "按任务报酬方式筛选；设置后只返回任务条目")
    private RewardType rewardType;
    private ContentSort sortBy = ContentSort.CREATED_AT;
}
