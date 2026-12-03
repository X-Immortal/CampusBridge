package com.campusbridge.agent;

import com.campusbridge.security.UserPrincipal;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;

/** 从 Spring Security 认证主体取得用户身份，并透传业务 API 所需的凭据。 */
@Component
public class CurrentUserAgentIdentityAdapter implements AgentIdentityPort {
    @Override
    public AgentActor requireActor(HttpServletRequest request) {
        if (!(request.getUserPrincipal() instanceof Authentication authentication)
                || !(authentication.getPrincipal() instanceof UserPrincipal principal)) {
            throw new AuthenticationCredentialsNotFoundException("Missing authenticated user");
        }
        return new AgentActor(principal.getUserId(), request.getHeader(HttpHeaders.AUTHORIZATION));
    }
}
