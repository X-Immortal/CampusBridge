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
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AccountReadServiceImpl implements AccountReadService, UserDetailsService {
    private final UserMapper users;
    private final CampusVerificationMapper verifications;
    private final ApiPaths apiPaths;

    @Override
    public UserDetails loadUserByUsername(String email) {
        var account = users.byEmail(email);
        if (account == null) {
            throw new UsernameNotFoundException("Unknown account");
        }
        return org.springframework.security.core.userdetails.User.withUsername(account.getId().toString())
                .password(account.getPasswordHash()).roles(account.getRole().name())
                .disabled(!Integer.valueOf(1).equals(account.getEnabled())).build();
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public PairAvailability lockPairAvailability(long actorId, long peerId) {
        var first = users.lockAvailability(Math.min(actorId, peerId));
        var second = users.lockAvailability(Math.max(actorId, peerId));
        var now = LocalDateTime.now().withNano(0);
        return actorId < peerId
                ? new PairAvailability(now, available(first), available(second))
                : new PairAvailability(now, available(second), available(first));
    }

    private boolean available(User user) {
        return user != null && Integer.valueOf(1).equals(user.getEnabled());
    }

    @Override
    public boolean exists(long userId) {
        return users.selectSessionIdentity(userId) != null;
    }

    @Override
    public boolean enabled(long userId) {
        return available(users.selectSessionIdentity(userId));
    }

    @Override
    public boolean verified(long userId) {
        return verifications.hasVerifiedSubmission(userId);
    }

    @Override
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public PagedResult<UserSearchView> search(long viewer, String keyword, int page, int size) {
        String filter = keyword == null || keyword.isBlank() ? null : keyword.strip();
        var result = users.search(Page.of(page, size), viewer, filter);
        return new PagedResult<>(result.getRecords().stream().map(row -> row.toView(apiPaths)).toList(),
                page, size, result.getTotal());
    }
}
