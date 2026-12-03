package com.campusbridge.ai.tool;

import com.campusbridge.ai.domain.TaskDraft;
import com.campusbridge.ai.events.EventRecorder;
import com.campusbridge.ai.gateway.model.FaultSwitch;
import com.campusbridge.ai.policy.PolicyContext;
import com.campusbridge.ai.policy.PolicyEngine;
import com.campusbridge.ai.policy.PolicyResult;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.Comparator;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 可信工具网关：鉴权验签 → 作用域幂等 → 令牌一次性与时效 → 策略 → 落库 → 记录。
 *
 * <p>顺序是有讲究的：<b>先验令牌签名/动作/会话归属，再按作用域查幂等并核对请求摘要，
 * 首次执行必须校验令牌未消费且未过期，再跑策略，最后才落库</b>。
 * 任何一步不通过都不会产生业务事实，而且失败原因会以事件形式留下。</p>
 */
@Component
public class ToolGateway {

    private static final Logger LOG = LoggerFactory.getLogger(ToolGateway.class);
    private static final String ACTION_CREATE_TASK = "createTask";
    private static final Duration DEFAULT_IDEMPOTENCY_TTL = Duration.ofHours(2);
    private static final int DEFAULT_MAX_IDEMPOTENT_ENTRIES = 5_000;

    private final TokenService tokenService;
    private final PolicyEngine policyEngine;
    private final TaskCommandPort taskCommands;
    private final EventRecorder events;
    private final Clock clock;
    private final FaultSwitch faultSwitch;
    private final Duration idempotencyTtl;
    private final int maxIdempotentEntries;

    private final Map<String, IdempotentEntry> idempotentResults = new ConcurrentHashMap<>();
    private final Object executionLock = new Object();

    @Autowired
    public ToolGateway(
            TokenService tokenService,
            PolicyEngine policyEngine,
            TaskCommandPort taskCommands,
            EventRecorder events,
            Clock clock,
            FaultSwitch faultSwitch) {
        this(tokenService, policyEngine, taskCommands, events, clock, faultSwitch,
                DEFAULT_IDEMPOTENCY_TTL, DEFAULT_MAX_IDEMPOTENT_ENTRIES);
    }

    public ToolGateway(
            TokenService tokenService,
            PolicyEngine policyEngine,
            TaskCommandPort taskCommands,
            EventRecorder events,
            Clock clock,
            FaultSwitch faultSwitch,
            Duration idempotencyTtl,
            int maxIdempotentEntries) {
        this.tokenService = tokenService;
        this.policyEngine = policyEngine;
        this.taskCommands = taskCommands;
        this.events = events;
        this.clock = clock;
        this.faultSwitch = faultSwitch;
        this.idempotencyTtl = idempotencyTtl;
        this.maxIdempotentEntries = Math.max(1, maxIdempotentEntries);
    }

    public ToolResult execute(
            String sessionId,
            Long requesterId,
            String authorizationHeader,
            TaskDraft draft,
            String tokenValue,
            String idempotencyKey,
            String traceId) {
        synchronized (executionLock) {
            TokenCheck signatureCheck = tokenService.verifySignature(tokenValue);
            if (!signatureCheck.ok()) {
                events.record("tool.denied", traceId, sessionId,
                        Map.of("reason", safe(signatureCheck.reason())));
                return ToolResult.denied(signatureCheck.reason(), List.of());
            }
            ConfirmToken authToken = signatureCheck.token();
            if (!ACTION_CREATE_TASK.equals(authToken.action())) {
                String reason = "这张令牌不是用来建单的（action=" + authToken.action() + "）";
                events.record("tool.denied", traceId, sessionId, Map.of("reason", reason));
                return ToolResult.denied(reason, List.of());
            }
            if (sessionId == null || !authToken.sessionId().equals(sessionId)) {
                String reason = "令牌不属于当前会话";
                events.record("tool.denied", traceId, sessionId, Map.of("reason", reason));
                return ToolResult.denied(reason, List.of());
            }

            String rawKey = idempotencyKey == null || idempotencyKey.isBlank()
                    ? "token:" + tokenValue
                    : idempotencyKey.trim();
            String scopedKey = requesterId + ":" + sessionId + ":" + ACTION_CREATE_TASK + ":" + rawKey;
            String requestDigest = requestDigest(draft, authToken);

            Instant now = clock.instant();
            purgeExpiredLocked(now);
            IdempotentEntry existing = idempotentResults.get(scopedKey);
            if (existing != null) {
                if (existing.requestDigest().equals(requestDigest)) {
                    events.record("tool.idempotent.replay", traceId, sessionId, Map.of(
                            "taskId", String.valueOf(existing.taskId()),
                            "idempotencyKey", rawKey));
                    return new ToolResult(true, true, existing.taskId(),
                            "这次请求之前已经成功过，没有重复建单", List.of());
                }
                String reason = "幂等键冲突：同一幂等键对应了不同的请求参数，已拒绝执行";
                events.record("tool.denied", traceId, sessionId, Map.of(
                        "reason", reason,
                        "idempotencyKey", rawKey));
                return ToolResult.denied(reason, List.of());
            }

            TokenCheck check = tokenService.verify(tokenValue);
            if (!check.ok()) {
                events.record("tool.denied", traceId, sessionId,
                        Map.of("reason", safe(check.reason())));
                return ToolResult.denied(check.reason(), List.of());
            }
            ConfirmToken token = check.token();

            PolicyContext context = PolicyContext.confirm(
                    LocalDateTime.now(clock), rawKey, true, token.taskVersion(), requesterId);
            PolicyResult policy = policyEngine.evaluate(draft, context);
            if (policy.blocked()) {
                events.record("policy.rejected", traceId, sessionId, Map.of(
                        "rules", policy.violations().stream().map(v -> v.ruleId()).toList(),
                        "messages", policy.messages()));
                return ToolResult.denied("有 " + policy.violations().size() + " 条业务规则没通过，没有建单",
                        policy.violations());
            }

            events.record("tool.request", traceId, sessionId, Map.of(
                    "action", ACTION_CREATE_TASK,
                    "taskVersion", token.taskVersion(),
                    "idempotencyKey", rawKey));
            if (faultSwitch.toolFail()) {
                Map<String, Object> payload = new LinkedHashMap<>();
                payload.put("action", ACTION_CREATE_TASK);
                payload.put("reason", "fault:tool_fail");
                payload.put("idempotencyKey", rawKey);
                events.record("tool.failure", traceId, sessionId, payload);
                return ToolResult.denied("工具故障开关已开启（tool_fail），本次没有落库", List.of());
            }
            try {
                Long taskId = taskCommands.createTask(draft, authorizationHeader, traceId);
                tokenService.consume(token.value());
                ToolResult result = ToolResult.success(taskId, false, "已创建任务 #" + taskId);
                Instant recordedAt = clock.instant();
                purgeExpiredLocked(recordedAt);
                if (!idempotentResults.containsKey(scopedKey)) {
                    while (idempotentResults.size() >= maxIdempotentEntries) {
                        evictOldestLocked();
                    }
                }
                idempotentResults.put(scopedKey, new IdempotentEntry(taskId, requestDigest, recordedAt));
                events.record("tool.success", traceId, sessionId, Map.of(
                        "taskId", String.valueOf(taskId),
                        "idempotencyKey", rawKey));
                return result;
            } catch (RuntimeException ex) {
                LOG.warn("工具执行失败：{}", ex.getMessage());
                Map<String, Object> payload = new LinkedHashMap<>();
                payload.put("action", ACTION_CREATE_TASK);
                payload.put("error", safe(ex.getMessage()));
                events.record("tool.failure", traceId, sessionId, payload);
                return ToolResult.denied("业务层拒绝了这次建单：" + safe(ex.getMessage()), List.of());
            }
        }
    }

    @Scheduled(fixedDelay = 60_000)
    public int purgeExpired() {
        synchronized (executionLock) {
            return purgeExpiredLocked(clock.instant());
        }
    }

    public int idempotentSize() {
        return idempotentResults.size();
    }

    private int purgeExpiredLocked(Instant now) {
        Instant cutoff = now.minus(idempotencyTtl);
        int removed = 0;
        Iterator<Map.Entry<String, IdempotentEntry>> it = idempotentResults.entrySet().iterator();
        while (it.hasNext()) {
            if (it.next().getValue().recordedAt().isBefore(cutoff)) {
                it.remove();
                removed++;
            }
        }
        return removed;
    }

    private void evictOldestLocked() {
        idempotentResults.entrySet().stream()
                .min(Comparator.comparing(entry -> entry.getValue().recordedAt()))
                .ifPresent(entry -> idempotentResults.remove(entry.getKey()));
    }

    private static String requestDigest(TaskDraft draft, ConfirmToken token) {
        StringBuilder canonical = new StringBuilder();
        canonical.append("v=").append(draft == null ? 0 : draft.version())
                .append("|d=").append(token == null || token.paramDigest() == null ? "" : token.paramDigest())
                .append("|s=");
        if (draft != null) {
            TreeMap<String, Object> sorted = new TreeMap<>(draft.businessSlots());
            for (Map.Entry<String, Object> entry : sorted.entrySet()) {
                canonical.append(entry.getKey()).append('=').append(entry.getValue()).append(';');
            }
        }
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] hash = md.digest(canonical.toString().getBytes(StandardCharsets.UTF_8));
            return Base64.getUrlEncoder().withoutPadding().encodeToString(hash);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 unavailable", e);
        }
    }

    private record IdempotentEntry(Long taskId, String requestDigest, Instant recordedAt) {
    }

    private static String safe(String value) {
        return value == null ? "未知原因" : value;
    }
}
