package com.campusbridge.account.service;

import com.campusbridge.account.dto.view.AdminUserView;
import com.campusbridge.common.page.PagedResult;

public interface AccountAdminService {
    PagedResult<AdminUserView> list(String keyword, Boolean enabled, Boolean verified, int page, int size);

    void disable(long userId, Integer days, String reason);

    void enable(long userId);

    void restoreExpiredAccounts();
}
