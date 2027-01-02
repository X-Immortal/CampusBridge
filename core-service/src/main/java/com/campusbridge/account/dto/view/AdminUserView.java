package com.campusbridge.account.dto.view;

import com.campusbridge.account.enums.UserRole;
import com.campusbridge.common.web.ApiPaths;
import java.time.LocalDateTime;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

public record AdminUserView(UUID userId, @Nullable String nickname, @Nullable String avatarUrl, String email,
                            UserRole role, boolean verified, boolean enabled, @Nullable LocalDateTime disabledUntil,
                            @Nullable String disabledReason, LocalDateTime createdAt) {
    public record Row(UUID userId, @Nullable String nickname, @Nullable UUID avatarFileId, String email,
                      UserRole role, boolean verified, boolean enabled, @Nullable LocalDateTime disabledUntil,
                      @Nullable String disabledReason, LocalDateTime createdAt) {
        public AdminUserView toView(ApiPaths apiPaths) {
            return new AdminUserView(userId, nickname, apiPaths.avatar(userId, avatarFileId), email, role, verified,
                    enabled,
                    disabledUntil, disabledReason, createdAt);
        }
    }
}
