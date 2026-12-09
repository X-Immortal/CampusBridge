package com.campusbridge.core.account.dto.view;

import java.time.LocalDateTime;

public record UserFollowView(long userId, String nickname, String avatarUrl, boolean verified,
                             boolean mutualFollow, LocalDateTime followedAt) {
}
