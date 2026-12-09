package com.campusbridge.core.account.service;

import com.campusbridge.core.account.dto.view.UserFollowSummary;
import com.campusbridge.core.account.dto.view.UserFollowView;
import com.campusbridge.core.common.PagedResult;

public interface UserFollowService {
    void follow(long follower, long followee);

    void unfollow(long follower, long followee);

    void unfollowBoth(long first, long second);

    PagedResult<UserFollowView> following(long userId, int page, int size);

    PagedResult<UserFollowView> followers(long userId, int page, int size);

    UserFollowSummary summary(long userId, Long viewer);
}
