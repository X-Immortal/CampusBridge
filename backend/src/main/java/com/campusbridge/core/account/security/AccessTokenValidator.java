package com.campusbridge.core.account.security;

import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jwt.Jwt;

public class AccessTokenValidator implements OAuth2TokenValidator<Jwt> {
    @Override
    public OAuth2TokenValidatorResult validate(Jwt jwt) {
        if ("ACCESS".equals(jwt.getClaims().get("tokenType"))
                && jwt.getClaims().get("sid") instanceof String sid && sid.matches("[0-9a-f-]{36}")
                && jwt.getClaims().get("accountId") instanceof Number id && id.longValue() > 0
                && Long.toString(id.longValue()).equals(jwt.getSubject()) && jwt.getExpiresAt() != null) {
            return OAuth2TokenValidatorResult.success();
        }
        return OAuth2TokenValidatorResult.failure(new OAuth2Error("invalid_token"));
    }
}
