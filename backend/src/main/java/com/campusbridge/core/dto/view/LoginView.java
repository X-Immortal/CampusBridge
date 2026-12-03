package com.campusbridge.core.dto.view;

import com.campusbridge.core.enums.UserRole;

public record LoginView(Long userId, String username, UserRole role, String token, String refreshToken) {
}
