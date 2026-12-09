package com.campusbridge.chat.dto.view;

import com.campusbridge.common.web.ApiPaths;
import java.time.LocalDateTime;

public record UserBlockView(Long id, Long blockerId, Long blockedId, String blockedNickname,
                            String blockedAvatarUrl, LocalDateTime createdAt) {

    public record Row(Long id, Long blockerId, Long blockedId, String blockedNickname,
                      Long avatarFileId, LocalDateTime createdAt) {
        public UserBlockView toView(ApiPaths apiPaths) {
            return new UserBlockView(id, blockerId, blockedId, blockedNickname,
                    apiPaths.avatar(blockedId, avatarFileId), createdAt);
        }
    }
}
