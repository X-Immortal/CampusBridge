package com.campusbridge.agent;

import com.campusbridge.common.CurrentUserResolver;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.stereotype.Component;

/**
 * 通过 1.0 {@link CurrentUserResolver} 解析当前已认证用户 ID 的适配器。
 */
@Component
public class CurrentUserAgentIdentityAdapter implements AgentIdentityPort {

    private final CurrentUserResolver currentUserResolver;

    public CurrentUserAgentIdentityAdapter(CurrentUserResolver currentUserResolver) {
        this.currentUserResolver = currentUserResolver;
    }

    @Override
    public Long requireCurrentUserId(HttpServletRequest request) {
        return currentUserResolver.requireCurrentUserId(request);
    }
}
