package com.campusbridge.account.dto.view;

import com.campusbridge.common.web.ApiPaths;
import java.time.LocalDateTime;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

public record UserFollowView(UUID userId, String nickname, @Nullable String avatarUrl, boolean verified,
                             boolean mutualFollow, LocalDateTime followedAt) {

    public record Row(UUID userId, String nickname, @Nullable UUID avatarFileId, boolean verified,
                      boolean mutualFollow, LocalDateTime followedAt) {
        public UserFollowView toView(ApiPaths apiPaths) {
            return new UserFollowView(userId, nickname, apiPaths.avatar(userId, avatarFileId),
                    verified, mutualFollow, followedAt);
        }
    }
}
