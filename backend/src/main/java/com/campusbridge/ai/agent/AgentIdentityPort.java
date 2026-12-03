package com.campusbridge.ai.agent;

import jakarta.servlet.http.HttpServletRequest;

/**
 * 2.0 Agent 与记忆模块获取当前已认证用户身份与透传凭据的端口，隔离底层认证与 Principal 实现细节。
 */
public interface AgentIdentityPort {

    AgentActor requireActor(HttpServletRequest request);
}
