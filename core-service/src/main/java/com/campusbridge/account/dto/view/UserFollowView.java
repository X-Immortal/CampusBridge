package com.campusbridge.account.dto.view;

import com.campusbridge.common.web.ApiPaths;
import java.time.LocalDateTime;
import org.jspecify.annotations.Nullable;

public record UserFollowView(long userId, String nickname, @Nullable String avatarUrl, boolean verified,
                             boolean mutualFollow, LocalDateTime followedAt) {

    public record Row(long userId, String nickname, @Nullable Long avatarFileId, boolean verified,
                      boolean mutualFollow, LocalDateTime followedAt) {
        public UserFollowView toView(ApiPaths apiPaths) {
            return new UserFollowView(userId, nickname, apiPaths.avatar(userId, avatarFileId),
                    verified, mutualFollow, followedAt);
        }
    }
}
