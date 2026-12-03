package com.campusbridge.core.discovery.service;

import com.campusbridge.core.common.PagedResult;
import com.campusbridge.core.discovery.dto.view.ContentItemView;
import com.campusbridge.core.common.enums.ContentItemType;
import com.campusbridge.core.discovery.enums.ContentSort;
import com.campusbridge.core.task.enums.RewardType;

import java.util.Set;

public interface ContentService {
    PagedResult<ContentItemView> listContent(
            String keyword,
            Set<ContentItemType> itemTypes,
            String categoryCode,
            String campus,
            String locationKeyword,
            String status,
            RewardType rewardType,
            ContentSort sortBy,
            Integer page,
            Integer size);
}
