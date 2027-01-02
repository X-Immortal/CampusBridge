package com.campusbridge.account.security;

import com.campusbridge.account.enums.UserRole;
import java.time.Instant;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class JwtTokenIssuer {
    public static final long LIFETIME_SECONDS = 900;
    private final JwtEncoder encoder;

    public String issueAccessToken(UUID accountId, UserRole role, boolean verified, String sid) {
        Instant now = Instant.now();
        var claims = JwtClaimsSet.builder().subject(accountId.toString())
                .claim("verified", verified).claim("role", role.name()).claim("sid", sid)
                .issuedAt(now).expiresAt(now.plusSeconds(LIFETIME_SECONDS)).build();
        return encoder.encode(JwtEncoderParameters.from(
                JwsHeader.with(MacAlgorithm.HS256).build(), claims)).getTokenValue();
    }
}
