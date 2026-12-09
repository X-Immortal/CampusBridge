package com.campusbridge.core.account.service.impl;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campusbridge.core.account.dto.view.UserSearchView;
import com.campusbridge.core.account.mapper.CampusVerificationMapper;
import com.campusbridge.core.common.ApiPaths;
import com.campusbridge.core.common.PagedResult;
import com.campusbridge.core.account.mapper.UserMapper;
import com.campusbridge.core.account.service.AccountReadService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class AccountReadServiceImpl implements AccountReadService {
    private final UserMapper users;
    private final CampusVerificationMapper verifications;
    private final ApiPaths apiPaths;

    @Override
    public boolean exists(long userId) {
        return users.selectSessionIdentity(userId) != null;
    }

    @Override
    public boolean enabled(long userId) {
        var user = users.selectSessionIdentity(userId);
        return user != null && Integer.valueOf(1).equals(user.getEnabled());
    }

    @Override
    public boolean verified(long userId) {
        return verifications.hasVerifiedSubmission(userId);
    }

    @Override
    public PagedResult<UserSearchView> search(String keyword, int page, int size) {
        String filter = keyword == null || keyword.isBlank() ? null : keyword.strip();
        var result = users.search(Page.of(page, size), filter);
        return new PagedResult<>(result.getRecords().stream().map(row -> row.toView(apiPaths)).toList(),
                page, size, result.getTotal());
    }
}
