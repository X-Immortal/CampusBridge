package com.campusbridge.core.integration;

import com.campusbridge.core.account.enums.UserRole;
import com.campusbridge.core.account.security.UserPrincipal;
import org.junit.jupiter.api.AfterEach;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

/** Supplies the request identity when database tests call secured services directly. */
public interface TestCaller {
    default long asCaller(long id, UserRole role, boolean verified) {
        var caller = new UserPrincipal(id, "00000000-0000-4000-8000-000000000001", role, verified);
        var context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(UsernamePasswordAuthenticationToken.authenticated(caller, null,
                caller.getAuthorities()));
        SecurityContextHolder.setContext(context);
        return id;
    }

    default long asVerified(long id) {
        return asCaller(id, UserRole.USER, true);
    }

    @AfterEach
    default void clearCaller() {
        SecurityContextHolder.clearContext();
    }
}
