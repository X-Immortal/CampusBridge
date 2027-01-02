package com.campusbridge.account.service;

import com.campusbridge.account.dto.view.AdminUserView;
import com.campusbridge.common.page.PagedResult;
import java.util.UUID;

public interface AccountAdminService {
    PagedResult<AdminUserView> list(String keyword, Boolean enabled, Boolean verified, int page, int size);

    void disable(UUID userId, Integer days, String reason);

    void enable(UUID userId);

    void restoreExpiredAccounts();
}
