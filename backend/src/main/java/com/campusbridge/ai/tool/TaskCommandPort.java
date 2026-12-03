package com.campusbridge.ai.tool;

import com.campusbridge.ai.domain.TaskDraft;

/**
 * 业务落地的唯一出口。Agent 层不直接碰 1.0 Service / Mapper：
 * 想建单只有这一条路，路径上必须过确认令牌、策略和幂等。
 */
public interface TaskCommandPort {

    Long createTask(TaskDraft draft, String authorizationHeader, String traceId);
}
