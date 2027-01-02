package com.campusbridge.account.service;

import com.campusbridge.account.dto.view.UserFollowSummary;
import com.campusbridge.account.dto.view.UserFollowView;
import com.campusbridge.common.page.PagedResult;
import java.util.UUID;

public interface UserFollowService {
    void follow(UUID follower, UUID followee);

    void unfollow(UUID follower, UUID followee);

    void unfollowBoth(UUID first, UUID second);

    PagedResult<UserFollowView> following(UUID userId, int page, int size);

    PagedResult<UserFollowView> followers(UUID userId, int page, int size);

    UserFollowSummary summary(UUID userId, UUID viewer);
}
