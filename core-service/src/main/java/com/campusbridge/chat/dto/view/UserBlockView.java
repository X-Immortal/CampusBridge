package com.campusbridge.chat.dto.view;

import com.campusbridge.common.web.ApiPaths;
import java.time.LocalDateTime;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

public record UserBlockView(UUID id, UUID blockerId, UUID blockedId, @Nullable String blockedNickname,
                            @Nullable String blockedAvatarUrl, LocalDateTime createdAt) {

    public record Row(UUID id, UUID blockerId, UUID blockedId, @Nullable String blockedNickname,
                      @Nullable UUID avatarFileId, LocalDateTime createdAt) {
        public UserBlockView toView(ApiPaths apiPaths) {
            return new UserBlockView(id, blockerId, blockedId, blockedNickname,
                    apiPaths.avatar(blockedId, avatarFileId), createdAt);
        }
    }
}
