package com.campusbridge.account.service;

import com.campusbridge.account.dto.view.UserSearchView;
import com.campusbridge.common.page.PagedResult;

public interface AccountReadService {
    java.time.LocalDateTime checkAvailablePair(long firstId, long secondId);
    boolean exists(long userId);
    boolean enabled(long userId);
    boolean verified(long userId);

    PagedResult<UserSearchView> search(String keyword, int page, int size);
}
