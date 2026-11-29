package com.campusbridge.ai;

import com.campusbridge.config.AiProperties;
import com.campusbridge.domain.DraftField;
import com.campusbridge.domain.TaskDraft;
import com.campusbridge.dto.request.RequestDtos;
import com.campusbridge.dto.view.TaskView;
import com.campusbridge.events.EventRecorder;
import com.campusbridge.gateway.model.FaultSwitch;
import com.campusbridge.policy.PolicyEngine;
import com.campusbridge.service.TaskService;
import com.campusbridge.tool.ConfirmToken;
import com.campusbridge.tool.ServiceTaskCommandAdapter;
import com.campusbridge.tool.TaskCommandPort;
import com.campusbridge.tool.TokenService;
import com.campusbridge.tool.ToolGateway;
import com.campusbridge.tool.ToolResult;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 覆盖 P1-2（公开描述不泄露原始 GOAL / 宿舍号）与 P1-4（ToolGateway 验签先于幂等、作用域隔离与载荷冲突拒绝）。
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
        when(taskCommands.createTask(eq(1L), any())).thenReturn(101L);
        ConfirmToken tokenA = tokenService.issue("s-A", "createTask", draft.version(), "digest-A");
        ConfirmToken tokenB = tokenService.issue("s-B", "createTask", draft.version(), "digest-B");

        ToolResult first = gateway.execute("s-A", 1L, draft, tokenA.value(), "shared-key", "tr-1");
        assertThat(first.ok()).isTrue();
        assertThat(first.taskId()).isEqualTo(101L);

        ToolResult forged = gateway.execute("s-A", 1L, draft, "v1.fake.0.invalid", "shared-key", "tr-2");
        assertThat(forged.ok()).isFalse();
        assertThat(forged.taskId()).isNull();

        ToolResult crossSession = gateway.execute("s-A", 1L, draft, tokenB.value(), "shared-key", "tr-3");
        assertThat(crossSession.ok()).isFalse();
        assertThat(crossSession.taskId()).isNull();
        assertThat(crossSession.message()).contains("不属于当前会话");

        ToolResult sameSessionReplay = gateway.execute("s-A", 1L, draft, tokenA.value(), "shared-key", "tr-4");
        assertThat(sameSessionReplay.ok()).isTrue();
        assertThat(sameSessionReplay.replay()).isTrue();
        assertThat(sameSessionReplay.taskId()).isEqualTo(101L);
        verify(taskCommands, times(1)).createTask(eq(1L), any());
    }

    @Test
    void sameIdempotencyKeyAcrossDifferentSessionsIsIsolated() {
        TaskDraft draftA = AiFixture.completeDraft();
        TaskDraft draftB = AiFixture.completeDraft();
        when(taskCommands.createTask(eq(1L), any())).thenReturn(201L, 202L);
        ConfirmToken tokenA = tokenService.issue("s-A", "createTask", draftA.version(), "digest-A");
        ConfirmToken tokenB = tokenService.issue("s-B", "createTask", draftB.version(), "digest-B");

        ToolResult first = gateway.execute("s-A", 1L, draftA, tokenA.value(), "same-key", "tr-a");
        ToolResult second = gateway.execute("s-B", 1L, draftB, tokenB.value(), "same-key", "tr-b");

        assertThat(first.ok()).isTrue();
        assertThat(first.taskId()).isEqualTo(201L);
        assertThat(second.ok()).isTrue();
        assertThat(second.replay()).isFalse();
        assertThat(second.taskId()).isEqualTo(202L);
        verify(taskCommands, times(2)).createTask(eq(1L), any());
    }

    @Test
    void sameScopedKeyWithDifferentPayloadIsRejectedWithoutReturningOldTaskId() {
        TaskDraft draft = AiFixture.completeDraft();
        when(taskCommands.createTask(eq(1L), any())).thenReturn(301L);
        ConfirmToken token = tokenService.issue("s-conflict", "createTask", draft.version(), "digest-1");

        ToolResult first = gateway.execute("s-conflict", 1L, draft, token.value(), "idem-conflict", "tr-1");
        assertThat(first.ok()).isTrue();
        assertThat(first.taskId()).isEqualTo(301L);

        draft.put(DraftField.REWARD_AMOUNT, 99, TaskDraft.Source.USER);
        ToolResult conflict = gateway.execute("s-conflict", 1L, draft, token.value(), "idem-conflict", "tr-2");
        assertThat(conflict.ok()).isFalse();
        assertThat(conflict.taskId()).isNull();
        assertThat(conflict.message()).contains("冲突");
        verify(taskCommands, times(1)).createTask(eq(1L), any());
    }

    @Test
    void consumedTokenCannotExecuteWithNewIdempotencyKey() {
        TaskDraft draft = AiFixture.completeDraft();
        when(taskCommands.createTask(eq(1L), any())).thenReturn(401L);
        ConfirmToken token = tokenService.issue("s-once", "createTask", draft.version(), "digest-1");

        ToolResult first = gateway.execute("s-once", 1L, draft, token.value(), "key-1", "tr-1");
        assertThat(first.ok()).isTrue();

        ToolResult second = gateway.execute("s-once", 1L, draft, token.value(), "key-2", "tr-2");
        assertThat(second.ok()).isFalse();
        assertThat(second.taskId()).isNull();
        assertThat(second.message()).contains("已经用过了");
        verify(taskCommands, times(1)).createTask(eq(1L), any());
    }

    @Test
    void adapterDescriptionNeverIncludesRawGoalAndRedactsDormRoom() {
        TaskService taskService = mock(TaskService.class);
        TaskView view = new TaskView();
        view.setId(501L);
        when(taskService.createTask(eq(1L), any())).thenReturn(view);

        ServiceTaskCommandAdapter adapter = new ServiceTaskCommandAdapter(taskService);
        TaskDraft draft = AiFixture.completeDraft();
        draft.put(DraftField.GOAL, "我脚受伤住在5号宿舍楼502室，帮取快递，不要暴露门牌号", TaskDraft.Source.USER);
        draft.put(DraftField.DELIVERY_LOCATION, "5号宿舍楼502室门口", TaskDraft.Source.USER);
        draft.put(DraftField.SHARE_DORM_ROOM, false, TaskDraft.Source.USER);

        Long createdId = adapter.createTask(1L, draft);
        assertThat(createdId).isEqualTo(501L);

        ArgumentCaptor<RequestDtos.CreateTaskRequest> captor =
                ArgumentCaptor.forClass(RequestDtos.CreateTaskRequest.class);
        verify(taskService).createTask(eq(1L), captor.capture());
        String description = captor.getValue().getDescription();
        assertThat(description).doesNotContain("脚受伤");
        assertThat(description).doesNotContain("502");
        assertThat(description).contains("取件地点：北门菜鸟驿站");
        assertThat(description).contains("完成标准：");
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
        when(taskCommands.createTask(eq(1L), any())).thenReturn(601L, 602L, 603L);

        ConfirmToken t1 = localTokens.issue("s-1", "createTask", draft.version(), "d1");
        assertThat(boundedGateway.execute("s-1", 1L, draft, t1.value(), "k-1", "tr-1").ok()).isTrue();
        clock.advanceSeconds(60);

        ConfirmToken t2 = localTokens.issue("s-2", "createTask", draft.version(), "d2");
        assertThat(boundedGateway.execute("s-2", 1L, draft, t2.value(), "k-2", "tr-2").ok()).isTrue();
        clock.advanceSeconds(60);

        ConfirmToken t3 = localTokens.issue("s-3", "createTask", draft.version(), "d3");
        assertThat(boundedGateway.execute("s-3", 1L, draft, t3.value(), "k-3", "tr-3").ok()).isTrue();

        assertThat(boundedGateway.idempotentSize()).isEqualTo(2);

        clock.advanceSeconds(9 * 60 + 30);
        int removed = boundedGateway.purgeExpired();
        assertThat(removed).isEqualTo(1);
        assertThat(boundedGateway.idempotentSize()).isEqualTo(1);
    }
}
