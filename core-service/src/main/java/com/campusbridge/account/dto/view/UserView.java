package com.campusbridge.account.dto.view;

import com.campusbridge.account.enums.UserRole;

import java.time.LocalDateTime;

public record UserView(
        Long id,
        String email,
        UserRole role,
        Boolean enabled,
        LocalDateTime createdAt) {
}
