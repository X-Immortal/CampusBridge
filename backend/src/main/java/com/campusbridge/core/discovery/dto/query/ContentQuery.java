package com.campusbridge.core.discovery.dto.query;

import com.campusbridge.core.common.PageQuery;
import com.campusbridge.core.common.enums.ContentItemType;
import com.campusbridge.core.discovery.enums.ContentSort;
import java.util.Set;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ContentQuery extends PageQuery {
    private String keyword;
    private Set<ContentItemType> itemTypes;
    private ContentSort sortBy = ContentSort.CREATED_AT;
}
