package com.campusbridge.core.discovery.dto.query;

import io.swagger.v3.oas.annotations.media.Schema;
import com.campusbridge.core.common.PageQuery;
import com.campusbridge.core.common.enums.ContentItemType;
import com.campusbridge.core.discovery.enums.ContentSort;
import java.util.Set;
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
    private ContentSort sortBy = ContentSort.CREATED_AT;
}
