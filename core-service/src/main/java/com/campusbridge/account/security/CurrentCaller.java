package com.campusbridge.account.security;

import com.campusbridge.account.enums.UserRole;
import java.util.UUID;
import org.springframework.security.core.context.SecurityContextHolder;

public final class CurrentCaller {
    private CurrentCaller() {
    }

    public static boolean isAdmin(UUID viewerId) {
        var authentication = SecurityContextHolder.getContext().getAuthentication();
        return authentication != null && authentication.getPrincipal() instanceof UserPrincipal caller
                && caller.getUserId().equals(viewerId) && caller.getRole() == UserRole.ADMIN;
    }
}
