package com.campusbridge.chat.dto.view;

import com.campusbridge.common.web.ApiPaths;
import java.time.LocalDateTime;
import org.jspecify.annotations.Nullable;

public record UserBlockView(Long id, Long blockerId, Long blockedId, @Nullable String blockedNickname,
                            @Nullable String blockedAvatarUrl, LocalDateTime createdAt) {

    public record Row(Long id, Long blockerId, Long blockedId, @Nullable String blockedNickname,
                      @Nullable Long avatarFileId, LocalDateTime createdAt) {
        public UserBlockView toView(ApiPaths apiPaths) {
            return new UserBlockView(id, blockerId, blockedId, blockedNickname,
                    apiPaths.avatar(blockedId, avatarFileId), createdAt);
        }
    }
}
