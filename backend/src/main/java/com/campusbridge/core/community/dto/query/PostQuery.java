package com.campusbridge.core.community.dto.query;

import com.campusbridge.core.common.PageQuery;
import com.campusbridge.core.community.enums.PostCategory;
import com.campusbridge.core.community.enums.PostStatus;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class PostQuery extends PageQuery {
    private String keyword;
    private PostCategory category;
    private PostStatus status;
}
