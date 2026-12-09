package com.campusbridge.core.account.dto.view;

import com.campusbridge.core.common.ApiPaths;
import java.time.LocalDateTime;

public record UserFollowView(long userId, String nickname, String avatarUrl, boolean verified,
                             boolean mutualFollow, LocalDateTime followedAt) {

    public record Row(long userId, String nickname, Long avatarFileId, boolean verified,
                      boolean mutualFollow, LocalDateTime followedAt) {
        public UserFollowView toView(ApiPaths apiPaths) {
            return new UserFollowView(userId, nickname, apiPaths.avatar(userId, avatarFileId),
                    verified, mutualFollow, followedAt);
        }
    }
}
