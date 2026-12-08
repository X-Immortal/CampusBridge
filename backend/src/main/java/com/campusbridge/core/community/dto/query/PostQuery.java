package com.campusbridge.core.community.dto.query;

import com.campusbridge.core.common.PageQuery;
import com.campusbridge.core.community.enums.PostStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class PostQuery extends PageQuery {
    private String keyword;
    @Schema(description = "按完整话题标签筛选")
    private String tag;
    private PostStatus status;
}
