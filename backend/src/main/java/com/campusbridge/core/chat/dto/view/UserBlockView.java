package com.campusbridge.core.chat.dto.view;

import com.campusbridge.core.common.ApiPaths;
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
