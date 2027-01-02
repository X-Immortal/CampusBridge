package com.campusbridge.account.security;

import com.campusbridge.account.enums.UserRole;
import java.util.UUID;
import org.springframework.core.convert.converter.Converter;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.InvalidBearerTokenException;
import org.springframework.stereotype.Component;

@Component
public class JwtUserAuthenticationConverter implements Converter<Jwt, AbstractAuthenticationToken> {
    @Override
    public AbstractAuthenticationToken convert(Jwt jwt) {
        if (jwt.getSubject() == null || jwt.getExpiresAt() == null
                || !(jwt.getClaims().get("verified") instanceof Boolean verified)
                || !(jwt.getClaims().get("sid") instanceof String sid)
                || !(jwt.getClaims().get("role") instanceof String role)) {
            throw new InvalidBearerTokenException("Missing access token identity");
        }
        try {
            UUID id = UUID.fromString(jwt.getSubject());
            if (!id.toString().equals(jwt.getSubject()) || !UUID.fromString(sid).toString().equals(sid)) {
                throw new IllegalArgumentException("Invalid subject or session ID");
            }
            var principal = new UserPrincipal(id, sid, UserRole.valueOf(role), verified);
            return UsernamePasswordAuthenticationToken.authenticated(principal, null, principal.getAuthorities());
        } catch (IllegalArgumentException ex) {
            throw new InvalidBearerTokenException("Invalid access token identity", ex);
        }
    }
}
