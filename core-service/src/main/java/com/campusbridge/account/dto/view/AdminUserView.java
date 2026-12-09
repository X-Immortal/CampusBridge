package com.campusbridge.account.dto.view;

import com.campusbridge.common.web.ApiPaths;
import com.campusbridge.account.enums.UserRole;
import com.campusbridge.credit.dto.view.CreditProfile;
import com.campusbridge.credit.enums.CreditLevel;
import java.time.LocalDateTime;

public record AdminUserView(long userId, String nickname, String avatarUrl, String email, UserRole role,
                            boolean verified, Integer creditScore, CreditLevel creditLevel, boolean enabled,
                            LocalDateTime disabledUntil, String disabledReason, LocalDateTime createdAt) {
    public record Row(long userId, String nickname, Long avatarFileId, String email, UserRole role,
                      boolean verified, boolean enabled, LocalDateTime disabledUntil, String disabledReason,
                      LocalDateTime createdAt) {
        public AdminUserView toView(CreditProfile credit, ApiPaths apiPaths) {
            return new AdminUserView(userId, nickname, apiPaths.avatar(userId, avatarFileId), email, role, verified,
                    credit == null ? null : credit.score(), credit == null ? null : credit.level(), enabled,
                    disabledUntil, disabledReason, createdAt);
        }
    }
}
