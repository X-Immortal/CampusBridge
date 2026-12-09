package com.campusbridge.core.account.service;

import com.campusbridge.core.account.dto.view.AdminUserView;
import com.campusbridge.core.common.PagedResult;

public interface AccountAdminService {
    PagedResult<AdminUserView> list(String keyword, Boolean enabled, Boolean verified, int page, int size);

    void disable(long userId, Integer days, String reason);

    void enable(long userId);

    void restoreExpiredAccounts();
}
