package com.campusbridge.support;

import com.campusbridge.account.enums.UserRole;
import com.campusbridge.account.security.UserPrincipal;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

/** Supplies the caller when a test bypasses the HTTP authentication filter. */
public interface TestCaller {
    String SESSION = "00000000-0000-4000-8000-000000000001";

    default UUID asCaller(UUID id, UserRole role, boolean verified) {
        var caller = new UserPrincipal(id, SESSION, role, verified);
        var context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(UsernamePasswordAuthenticationToken.authenticated(caller, null,
                caller.getAuthorities()));
        SecurityContextHolder.setContext(context);
        return id;
    }

    default UUID asVerified(UUID id) {
        return asCaller(id, UserRole.USER, true);
    }

    @AfterEach
    default void clearCaller() {
        SecurityContextHolder.clearContext();
    }
}
