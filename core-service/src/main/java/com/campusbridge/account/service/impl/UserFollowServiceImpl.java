package com.campusbridge.account.service.impl;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campusbridge.account.dto.view.UserFollowSummary;
import com.campusbridge.account.dto.view.UserFollowView;
import com.campusbridge.account.mapper.UserFollowMapper;
import com.campusbridge.account.mapper.UserMapper;
import com.campusbridge.account.service.AccountReadService;
import com.campusbridge.account.service.UserFollowService;
import com.campusbridge.common.store.OrderedUserPair;
import com.campusbridge.common.web.ApiPaths;
import com.campusbridge.common.error.BusinessException;
import com.campusbridge.common.error.ErrorCode;
import com.campusbridge.common.page.PagedResult;
import com.campusbridge.common.enums.NotificationType;
import com.campusbridge.common.event.NotificationRequested;
import com.campusbridge.common.spi.RelatedType;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class UserFollowServiceImpl implements UserFollowService {
    private final UserFollowMapper follows;
    private final UserMapper users;
    private final AccountReadService accounts;
    private final ApplicationEventPublisher events;
    private final ApiPaths apiPaths;

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void follow(UUID follower, UUID followee) {
        if (follower.equals(followee)) {
            throw new BusinessException(ErrorCode.INVALID_REQUEST, "不能关注自己");
        }
        if (!Integer.valueOf(1).equals(users.enabledForShare(followee))) {
            throw new BusinessException(ErrorCode.USER_NOT_FOUND);
        }
        try {
            if (follows.insert(follower, followee) != 1) {
                throw new BusinessException(ErrorCode.RESOURCE_CONFLICT);
            }
        } catch (DuplicateKeyException ex) {
            return;
        }
        events.publishEvent(new NotificationRequested(followee, NotificationType.USER_FOLLOWED,
                "新增关注", "有同学关注了你。", RelatedType.USER, follower, follower, null));
    }

    @Override
    @Transactional
    public void unfollow(UUID follower, UUID followee) {
        follows.delete(follower, followee);
    }

    @Override
    @Transactional
    public void unfollowBoth(UUID first, UUID second) {
        var pair = new OrderedUserPair(first, second);
        follows.delete(pair.first(), pair.second());
        follows.delete(pair.second(), pair.first());
    }

    @Override
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public PagedResult<UserFollowView> following(UUID userId, int page, int size) {
        return connections(userId, page, size, true);
    }

    @Override
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public PagedResult<UserFollowView> followers(UUID userId, int page, int size) {
        return connections(userId, page, size, false);
    }

    private PagedResult<UserFollowView> connections(UUID userId, int page, int size, boolean following) {
        if (!accounts.exists(userId)) {
            throw new BusinessException(ErrorCode.USER_NOT_FOUND);
        }
        var result = follows.selectConnections(Page.of(page, size), userId, following);
        return new PagedResult<>(result.getRecords().stream().map(row -> row.toView(apiPaths)).toList(),
                page, size, result.getTotal());
    }

    @Override
    public UserFollowSummary summary(UUID userId, UUID viewer) {
        return follows.selectSummary(userId, viewer);
    }
}
