package com.campusbridge.account.security;

import com.campusbridge.account.enums.UserRole;
import java.security.Principal;
import java.util.List;
import java.util.UUID;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

@Getter
@RequiredArgsConstructor
public class UserPrincipal implements Principal {
    private final UUID userId;
    private final String sid;
    private final UserRole role;
    private final boolean verified;

    @Override
    public String getName() {
        return userId.toString();
    }

    public List<SimpleGrantedAuthority> getAuthorities() {
        return List.of(new SimpleGrantedAuthority("ROLE_" + role.name()));
    }
}
