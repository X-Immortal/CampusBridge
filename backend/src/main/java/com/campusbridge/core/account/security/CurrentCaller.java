package com.campusbridge.core.account.security;

import com.campusbridge.core.account.enums.UserRole;
import org.springframework.security.core.context.SecurityContextHolder;

public final class CurrentCaller {
    private CurrentCaller() {
    }

    public static boolean isAdmin(Long viewerId) {
        var authentication = SecurityContextHolder.getContext().getAuthentication();
        return authentication != null && authentication.getPrincipal() instanceof UserPrincipal caller
                && caller.getUserId().equals(viewerId) && caller.getRole() == UserRole.ADMIN;
    }
}
