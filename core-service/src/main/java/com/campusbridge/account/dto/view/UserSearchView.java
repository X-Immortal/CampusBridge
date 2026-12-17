package com.campusbridge.account.dto.view;

import com.campusbridge.common.enums.Campus;
import com.campusbridge.common.web.ApiPaths;

public record UserSearchView(long userId, String nickname, String avatarUrl, Campus campus, boolean verified) {

    public record Row(long userId, String nickname, Long avatarFileId, Campus campus, boolean verified) {
        public UserSearchView toView(ApiPaths apiPaths) {
            return new UserSearchView(userId, nickname, apiPaths.avatar(userId, avatarFileId), campus, verified);
        }
    }
}
