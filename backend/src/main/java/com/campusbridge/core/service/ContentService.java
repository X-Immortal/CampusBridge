package com.campusbridge.core.service;

import com.campusbridge.core.common.PagedResult;
import com.campusbridge.core.dto.view.ContentItemView;
import com.campusbridge.core.enums.ContentItemType;
import com.campusbridge.core.enums.ContentSort;
import com.campusbridge.core.enums.RewardType;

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
