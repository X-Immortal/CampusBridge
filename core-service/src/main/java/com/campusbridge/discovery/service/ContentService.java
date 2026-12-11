package com.campusbridge.discovery.service;

import com.campusbridge.common.page.PagedResult;
import com.campusbridge.discovery.dto.query.ContentQuery;
import com.campusbridge.discovery.dto.view.ContentItemView;

public interface ContentService {
    PagedResult<ContentItemView> listContent(ContentQuery query, Long viewerId);
}
