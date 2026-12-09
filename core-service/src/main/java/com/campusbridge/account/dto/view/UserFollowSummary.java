package com.campusbridge.account.dto.view;

public record UserFollowSummary(long followingCount, long followerCount, boolean followedByCurrentUser,
                                boolean mutualFollow) {
}
