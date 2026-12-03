package com.campusbridge.ai;

import com.campusbridge.ai.config.AiProperties;
import com.campusbridge.ai.domain.DraftField;
import com.campusbridge.ai.domain.TaskDraft;
import com.campusbridge.ai.events.EventRecorder;
import com.campusbridge.ai.gateway.model.FaultSwitch;
import com.campusbridge.ai.policy.PolicyEngine;
import com.campusbridge.ai.tool.ConfirmToken;
import com.campusbridge.ai.tool.TaskCommandPort;
import com.campusbridge.ai.tool.TokenService;
import com.campusbridge.ai.tool.ToolGateway;
import com.campusbridge.ai.tool.ToolResult;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 覆盖 P1-4（ToolGateway 验签先于幂等、作用域隔离与载荷冲突拒绝）及幂等缓存清理。
 */
class ToolGatewaySecurityTest {

    private EventRecorder events;
    private TaskCommandPort taskCommands;
    private TokenService tokenService;
    private ToolGateway gateway;

    @BeforeEach
    void setUp() {
        AiProperties properties = AiFixture.properties("rule");
        events = mock(EventRecorder.class);
        taskCommands = mock(TaskCommandPort.class);
        tokenService = new TokenService(properties, AiFixture.CLOCK);
        PolicyEngine policyEngine = AiFixture.policyEngine(AiFixture.ontology());
        gateway = new ToolGateway(
                tokenService, policyEngine, taskCommands, events, AiFixture.CLOCK, new FaultSwitch(properties));
    }

    @Test
    void invalidOrCrossSessionTokenRejectedEvenWhenIdempotencyKeyExists() {
        TaskDraft draft = AiFixture.completeDraft();
        when(taskCommands.createTask(any(), any(), any())).thenReturn(101L);
        ConfirmToken tokenA = tokenService.issue("s-A", "createTask", draft.version(), "digest-A");
        ConfirmToken tokenB = tokenService.issue("s-B", "createTask", draft.version(), "digest-B");

        ToolResult first = gateway.execute("s-A", 1L, "Bearer t", draft, tokenA.value(), "shared-key", "tr-1");
        assertThat(first.ok()).isTrue();
        assertThat(first.taskId()).isEqualTo(101L);

        ToolResult forged = gateway.execute("s-A", 1L, "Bearer t", draft, "v1.fake.0.invalid", "shared-key", "tr-2");
        assertThat(forged.ok()).isFalse();
        assertThat(forged.taskId()).isNull();

        ToolResult crossSession = gateway.execute("s-A", 1L, "Bearer t", draft, tokenB.value(), "shared-key", "tr-3");
        assertThat(crossSession.ok()).isFalse();
        assertThat(crossSession.taskId()).isNull();
        assertThat(crossSession.message()).contains("不属于当前会话");

        ToolResult sameSessionReplay = gateway.execute(
                "s-A", 1L, "Bearer t", draft, tokenA.value(), "shared-key", "tr-4");
        assertThat(sameSessionReplay.ok()).isTrue();
        assertThat(sameSessionReplay.replay()).isTrue();
        assertThat(sameSessionReplay.taskId()).isEqualTo(101L);
        verify(taskCommands, times(1)).createTask(any(), any(), any());
    }

    @Test
    void sameIdempotencyKeyAcrossDifferentSessionsIsIsolated() {
        TaskDraft draftA = AiFixture.completeDraft();
        TaskDraft draftB = AiFixture.completeDraft();
        when(taskCommands.createTask(any(), any(), any())).thenReturn(201L, 202L);
        ConfirmToken tokenA = tokenService.issue("s-A", "createTask", draftA.version(), "digest-A");
        ConfirmToken tokenB = tokenService.issue("s-B", "createTask", draftB.version(), "digest-B");

        ToolResult first = gateway.execute("s-A", 1L, "Bearer t", draftA, tokenA.value(), "same-key", "tr-a");
        ToolResult second = gateway.execute("s-B", 1L, "Bearer t", draftB, tokenB.value(), "same-key", "tr-b");

        assertThat(first.ok()).isTrue();
        assertThat(first.taskId()).isEqualTo(201L);
        assertThat(second.ok()).isTrue();
        assertThat(second.replay()).isFalse();
        assertThat(second.taskId()).isEqualTo(202L);
        verify(taskCommands, times(2)).createTask(any(), any(), any());
    }

    @Test
    void sameScopedKeyWithDifferentPayloadIsRejectedWithoutReturningOldTaskId() {
        TaskDraft draft = AiFixture.completeDraft();
        when(taskCommands.createTask(any(), any(), any())).thenReturn(301L);
        ConfirmToken token = tokenService.issue("s-conflict", "createTask", draft.version(), "digest-1");

        ToolResult first = gateway.execute("s-conflict", 1L, "Bearer t", draft, token.value(), "idem-conflict", "tr-1");
        assertThat(first.ok()).isTrue();
        assertThat(first.taskId()).isEqualTo(301L);

        draft.put(DraftField.REWARD_AMOUNT, 99, TaskDraft.Source.USER);
        ToolResult conflict = gateway.execute(
                "s-conflict", 1L, "Bearer t", draft, token.value(), "idem-conflict", "tr-2");
        assertThat(conflict.ok()).isFalse();
        assertThat(conflict.taskId()).isNull();
        assertThat(conflict.message()).contains("冲突");
        verify(taskCommands, times(1)).createTask(any(), any(), any());
    }

    @Test
    void consumedTokenCannotExecuteWithNewIdempotencyKey() {
        TaskDraft draft = AiFixture.completeDraft();
        when(taskCommands.createTask(any(), any(), any())).thenReturn(401L);
        ConfirmToken token = tokenService.issue("s-once", "createTask", draft.version(), "digest-1");

        ToolResult first = gateway.execute("s-once", 1L, "Bearer t", draft, token.value(), "key-1", "tr-1");
        assertThat(first.ok()).isTrue();

        ToolResult second = gateway.execute("s-once", 1L, "Bearer t", draft, token.value(), "key-2", "tr-2");
        assertThat(second.ok()).isFalse();
        assertThat(second.taskId()).isNull();
        assertThat(second.message()).contains("已经用过了");
        verify(taskCommands, times(1)).createTask(any(), any(), any());
    }

    @Test
    void purgeExpiredAndMaxEntriesBoundIdempotentCache() {
        AiProperties properties = AiFixture.properties("rule");
        TokenServiceTest.MutableClock clock =
                new TokenServiceTest.MutableClock(AiFixture.CLOCK.instant());
        TokenService localTokens = new TokenService(properties, clock);
        ToolGateway boundedGateway = new ToolGateway(
                localTokens,
                AiFixture.policyEngine(AiFixture.ontology()),
                taskCommands,
                events,
                clock,
                new FaultSwitch(properties),
                Duration.ofMinutes(10),
                2);

        TaskDraft draft = AiFixture.completeDraft();
        when(taskCommands.createTask(any(), any(), any())).thenReturn(601L, 602L, 603L);

        ConfirmToken t1 = localTokens.issue("s-1", "createTask", draft.version(), "d1");
        assertThat(boundedGateway.execute("s-1", 1L, "Bearer t", draft, t1.value(), "k-1", "tr-1").ok()).isTrue();
        clock.advanceSeconds(60);

        ConfirmToken t2 = localTokens.issue("s-2", "createTask", draft.version(), "d2");
        assertThat(boundedGateway.execute("s-2", 1L, "Bearer t", draft, t2.value(), "k-2", "tr-2").ok()).isTrue();
        clock.advanceSeconds(60);

        ConfirmToken t3 = localTokens.issue("s-3", "createTask", draft.version(), "d3");
        assertThat(boundedGateway.execute("s-3", 1L, "Bearer t", draft, t3.value(), "k-3", "tr-3").ok()).isTrue();

        assertThat(boundedGateway.idempotentSize()).isEqualTo(2);

        clock.advanceSeconds(9 * 60 + 30);
        int removed = boundedGateway.purgeExpired();
        assertThat(removed).isEqualTo(1);
        assertThat(boundedGateway.idempotentSize()).isEqualTo(1);
    }
}
