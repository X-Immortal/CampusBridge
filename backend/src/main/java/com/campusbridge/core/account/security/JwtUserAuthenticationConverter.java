package com.campusbridge.core.account.security;

import com.campusbridge.core.account.entity.User;
import com.campusbridge.core.account.enums.UserRole;
import com.campusbridge.core.account.mapper.UserMapper;
import com.campusbridge.core.account.session.SessionAccess;
import com.campusbridge.core.common.BusinessException;
import lombok.RequiredArgsConstructor;
import org.springframework.core.convert.converter.Converter;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.InvalidBearerTokenException;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class JwtUserAuthenticationConverter implements Converter<Jwt, AbstractAuthenticationToken> {
    private final UserMapper users;
    private final SessionAccess sessions;

    @Override
    public AbstractAuthenticationToken convert(Jwt jwt) {
        User user = users.selectSessionIdentity(Long.valueOf(jwt.getSubject()));
        String sid = jwt.getClaimAsString("sid");
        if (user == null || !active(user.getId(), sid) || !Integer.valueOf(1).equals(user.getEnabled())
                || (user.getRole() != UserRole.USER && user.getRole() != UserRole.ADMIN)) {
            throw new InvalidBearerTokenException("Account is unavailable");
        }
        UserPrincipal principal = new UserPrincipal(user, sid);
        principal.eraseCredentials();
        return UsernamePasswordAuthenticationToken.authenticated(principal, null, principal.getAuthorities());
    }

    private boolean active(long userId, String sid) {
        try {
            return sessions.active(userId, sid);
        } catch (BusinessException ex) {
            throw new OAuth2AuthenticationException(new OAuth2Error("temporarily_unavailable"), ex);
        }
    }
}
