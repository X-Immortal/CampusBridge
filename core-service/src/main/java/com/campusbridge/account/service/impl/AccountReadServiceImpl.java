package com.campusbridge.account.service.impl;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campusbridge.account.dto.view.UserSearchView;
import com.campusbridge.account.entity.User;
import com.campusbridge.account.mapper.CampusVerificationMapper;
import com.campusbridge.account.mapper.UserMapper;
import com.campusbridge.account.service.AccountReadService;
import com.campusbridge.common.page.PagedResult;
import com.campusbridge.common.web.ApiPaths;
import java.time.LocalDateTime;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AccountReadServiceImpl implements AccountReadService {
    private final UserMapper users;
    private final CampusVerificationMapper verifications;
    private final ApiPaths apiPaths;

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public PairAvailability lockPairAvailability(long actorId, long peerId) {
        var first = users.lockAvailability(Math.min(actorId, peerId));
        var second = users.lockAvailability(Math.max(actorId, peerId));
        var now = LocalDateTime.now().withNano(0);
        return actorId < peerId
                ? new PairAvailability(now, available(first, now), available(second, now))
                : new PairAvailability(now, available(second, now), available(first, now));
    }

    private boolean available(User user, LocalDateTime now) {
        return user != null && (user.getEnabled() == 1
                || user.getDisabledUntil() != null && !user.getDisabledUntil().isAfter(now));
    }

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
