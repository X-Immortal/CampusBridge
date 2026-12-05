package com.campusbridge.core.discovery.service;

import com.campusbridge.core.common.PagedResult;
import com.campusbridge.core.discovery.dto.query.ContentQuery;
import com.campusbridge.core.discovery.dto.view.ContentItemView;

public interface ContentService {
    PagedResult<ContentItemView> listContent(ContentQuery query);
}
