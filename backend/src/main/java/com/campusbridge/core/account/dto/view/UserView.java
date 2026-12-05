package com.campusbridge.core.account.dto.view;

import com.campusbridge.core.account.enums.UserRole;

import java.time.LocalDateTime;

public record UserView(
        Long id,
        String email,
        UserRole role,
        Boolean enabled,
        LocalDateTime createdAt) {
}
