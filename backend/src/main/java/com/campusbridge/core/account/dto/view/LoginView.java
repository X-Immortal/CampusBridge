package com.campusbridge.core.account.dto.view;

import com.campusbridge.core.account.enums.UserRole;

public record LoginView(Long userId, String username, UserRole role, String token, String refreshToken) {
}
