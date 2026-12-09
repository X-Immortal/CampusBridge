package com.campusbridge.core.account.dto.view;

public record UserFollowSummary(long followingCount, long followerCount, boolean followedByCurrentUser,
                                boolean mutualFollow) {
}
