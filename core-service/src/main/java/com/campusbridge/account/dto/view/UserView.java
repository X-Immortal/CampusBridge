package com.campusbridge.account.dto.view;

import com.campusbridge.account.enums.UserRole;
import java.time.LocalDateTime;
import java.util.UUID;

public record UserView(
        UUID id,
        String email,
        UserRole role,
        Boolean enabled,
        LocalDateTime createdAt) {
}
