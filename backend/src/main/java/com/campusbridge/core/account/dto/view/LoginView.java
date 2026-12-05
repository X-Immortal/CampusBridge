package com.campusbridge.core.account.dto.view;

import com.campusbridge.core.account.enums.UserRole;

public record LoginView(long userId, String nickname, UserRole role, boolean verified, String accessToken) {
}
