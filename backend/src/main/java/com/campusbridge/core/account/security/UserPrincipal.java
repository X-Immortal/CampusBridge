package com.campusbridge.core.account.security;

import com.campusbridge.core.account.entity.User;
import com.campusbridge.core.account.enums.UserRole;
import lombok.Getter;
import org.springframework.security.core.CredentialsContainer;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.util.Collection;
import java.util.List;

@Getter
public class UserPrincipal implements UserDetails, CredentialsContainer {
    private static final long serialVersionUID = 1L;

    private final Long userId;
    private final String username;
    private final String sid;
    private final UserRole role;
    private final boolean enabled;
    private String password;

    public UserPrincipal(User user) {
        this(user, null);
    }

    public UserPrincipal(User user, String sid) {
        this.sid = sid;
        userId = user.getId();
        username = String.valueOf(userId);
        role = user.getRole();
        enabled = Integer.valueOf(1).equals(user.getEnabled());
        password = user.getPasswordHash();
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return List.of(new SimpleGrantedAuthority("ROLE_" + role.name()));
    }

    @Override
    public void eraseCredentials() {
        password = null;
    }
}
