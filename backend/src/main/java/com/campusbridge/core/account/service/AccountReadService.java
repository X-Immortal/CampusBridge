package com.campusbridge.core.account.service;

import com.campusbridge.core.account.dto.view.UserSearchView;
import com.campusbridge.core.common.PagedResult;

public interface AccountReadService {
    boolean exists(long userId);
    boolean enabled(long userId);
    boolean verified(long userId);

    PagedResult<UserSearchView> search(String keyword, int page, int size);
}
