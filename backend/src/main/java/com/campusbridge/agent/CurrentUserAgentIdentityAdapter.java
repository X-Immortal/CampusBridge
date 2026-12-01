package com.campusbridge.agent;

import com.campusbridge.common.CurrentUserResolver;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;

/**
 * 通过 1.0 {@link CurrentUserResolver} 解析当前已认证用户 ID 并保留原始 Authorization 请求头的适配器。
 */
@Component
public class CurrentUserAgentIdentityAdapter implements AgentIdentityPort {

    private final CurrentUserResolver currentUserResolver;

    public CurrentUserAgentIdentityAdapter(CurrentUserResolver currentUserResolver) {
        this.currentUserResolver = currentUserResolver;
    }

    @Override
    public AgentActor requireActor(HttpServletRequest request) {
        Long userId = currentUserResolver.requireCurrentUserId(request);
        String authorizationHeader = request == null ? null : request.getHeader(HttpHeaders.AUTHORIZATION);
        return new AgentActor(userId, authorizationHeader);
    }
}
