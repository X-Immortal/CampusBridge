package com.campusbridge.account.service.impl;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campusbridge.account.dto.view.UserSearchView;
import com.campusbridge.account.entity.User;
import com.campusbridge.account.mapper.CampusVerificationMapper;
import com.campusbridge.account.mapper.UserMapper;
import com.campusbridge.account.service.AccountReadService;
import com.campusbridge.common.page.PagedResult;
import com.campusbridge.common.store.OrderedUserPair;
import com.campusbridge.common.web.ApiPaths;
import java.time.LocalDateTime;
import java.util.UUID;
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
    public PairAvailability lockPairAvailability(UUID actorId, UUID peerId) {
        var pair = new OrderedUserPair(actorId, peerId);
        var first = users.lockAvailability(pair.first());
        var second = users.lockAvailability(pair.second());
        var now = LocalDateTime.now().withNano(0);
        return actorId.equals(pair.first())
                ? new PairAvailability(now, available(first), available(second))
                : new PairAvailability(now, available(second), available(first));
    }

    private boolean available(User user) {
        return user != null && Integer.valueOf(1).equals(user.getEnabled());
    }

    @Override
    public boolean exists(UUID userId) {
        return users.selectSessionIdentity(userId) != null;
    }

    @Override
    public boolean enabled(UUID userId) {
        return available(users.selectSessionIdentity(userId));
    }

    @Override
    public boolean verified(UUID userId) {
        return verifications.hasVerifiedSubmission(userId);
    }

    @Override
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public PagedResult<UserSearchView> search(UUID viewer, String keyword, int page, int size) {
        String filter = keyword == null || keyword.isBlank() ? null : keyword.strip();
        var result = users.search(Page.of(page, size), viewer, filter);
        return new PagedResult<>(result.getRecords().stream().map(row -> row.toView(apiPaths)).toList(),
                page, size, result.getTotal());
    }
}
