package com.campusbridge.core.account.security;

import com.campusbridge.core.account.enums.UserRole;
import java.time.Instant;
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
    private final JwtEncoder encoder;

    public String issueAccessToken(Long accountId, UserRole role, String sid) {
        Instant now = Instant.now();
        var claims = JwtClaimsSet.builder().subject(accountId.toString()).claim("accountId", accountId)
                .claim("tokenType", "ACCESS").claim("role", role.name()).claim("sid", sid)
                .issuedAt(now).expiresAt(now.plusSeconds(900)).build();
        return encoder.encode(JwtEncoderParameters.from(
                JwsHeader.with(MacAlgorithm.HS256).build(), claims)).getTokenValue();
    }
}
