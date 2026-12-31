package com.campusbridge.account.dto.view;

import com.campusbridge.common.enums.Campus;
import com.campusbridge.common.web.ApiPaths;
import io.swagger.v3.oas.annotations.media.Schema;
import org.jspecify.annotations.Nullable;

public record UserSearchView(long userId, String nickname, @Nullable String avatarUrl,
                             @Schema(enumAsRef = true) @Nullable Campus campus, boolean verified,
                             @Nullable String college, @Nullable String bio, boolean followedByCurrentUser) {

    public record Row(long userId, String nickname, @Nullable Long avatarFileId, @Nullable Campus campus,
                      boolean verified, @Nullable String college, @Nullable String bio,
                      boolean followedByCurrentUser) {
        public UserSearchView toView(ApiPaths apiPaths) {
            return new UserSearchView(userId, nickname, apiPaths.avatar(userId, avatarFileId), campus, verified,
                    college, bio, followedByCurrentUser);
        }
    }
}
