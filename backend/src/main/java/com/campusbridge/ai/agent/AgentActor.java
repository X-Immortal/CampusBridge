package com.campusbridge.ai.agent;

/**
 * 2.0 Agent 与记忆模块接收的当前已认证请求主体与凭据。
 */
public record AgentActor(Long userId, String authorizationHeader) {
}
