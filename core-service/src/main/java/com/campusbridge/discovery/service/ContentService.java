package com.campusbridge.discovery.service;

import com.campusbridge.common.page.PagedResult;
import com.campusbridge.discovery.dto.query.ContentQuery;
import com.campusbridge.discovery.dto.query.ContentTitleQuery;
import com.campusbridge.discovery.dto.view.ContentItemView;
import com.campusbridge.discovery.dto.view.ContentTitleView;
import java.util.List;
import java.util.UUID;

public interface ContentService {
    List<ContentTitleView> titles(ContentTitleQuery query, UUID viewer);

    PagedResult<ContentItemView> listContent(ContentQuery query, UUID viewerId);
}
