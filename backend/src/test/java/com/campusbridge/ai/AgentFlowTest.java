package com.campusbridge.ai;

import com.campusbridge.agent.AgentOrchestrator;
import com.campusbridge.agent.AssistantException;
import com.campusbridge.agent.ClarificationPolicy;
import com.campusbridge.agent.SessionStore;
import com.campusbridge.agent.dto.AnswerRequest;
import com.campusbridge.agent.dto.AssistantResponse;
import com.campusbridge.agent.dto.StartRequest;
import com.campusbridge.config.AiProperties;
import com.campusbridge.domain.ClarificationQuestion;
import com.campusbridge.events.EventRecorder;
import com.campusbridge.gateway.model.FaultSwitch;
import com.campusbridge.gateway.model.ModelCache;
import com.campusbridge.gateway.model.ModelGateway;
import com.campusbridge.gateway.model.ModelQuota;
import com.campusbridge.gateway.model.ModelRouter;
import com.campusbridge.gateway.model.OpenAiCompatibleClient;
import com.campusbridge.gateway.model.RuleModelClient;
import com.campusbridge.memory.MemoryService;
import com.campusbridge.memory.MemoryStore;
import com.campusbridge.memory.MemoryType;
import com.campusbridge.ontology.OntologyRegistry;
import com.campusbridge.policy.PolicyEngine;
import com.campusbridge.schema.CardFactory;
import com.campusbridge.schema.ChoiceOption;
import com.campusbridge.schema.SchemaValidator;
import com.campusbridge.tool.TaskCommandPort;
import com.campusbridge.tool.TokenService;
import com.campusbridge.tool.ToolGateway;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 整条链路：理解 → 追问（可能多轮）→ 比较 → 确认 → 建单 → 重复确认不重复建单。
 * 这条测试就是评审那天要演的那条路径。
 */
class AgentFlowTest {

    private final EventRecorder events = mock(EventRecorder.class);
    private final TaskCommandPort taskCommands = mock(TaskCommandPort.class);
    private final MemoryService memoryService = new MemoryService(new MemoryStore());
    private final com.campusbridge.events.StreamEventLog streamEvents =
            new com.campusbridge.events.StreamEventLog();

    private AgentOrchestrator orchestrator;

    @BeforeEach
    void setUp() {
        when(taskCommands.createTask(any(), any())).thenReturn(99L);
        orchestrator = build(AiFixture.properties("rule"));
    }

    private static final Long ACTOR_ID = 1L;
    private static final Long OTHER_ACTOR_ID = 2L;

    @Test
    void 缺信息时先追问_补全后出比较卡() {
        AssistantResponse start = orchestrator.start(ACTOR_ID, new StartRequest("帮我取个快递", Map.of()));
        assertThat(start.card().kind()).isEqualTo("clarification");
        assertThat(start.unknowns()).hasSize(3);
        assertThat(start.card().blocks()).anyMatch(b -> "Field".equals(b.type()));

        AssistantResponse after = answerAllRounds(start);
        assertThat(after.card().kind()).isEqualTo("comparison");
        assertThat(after.card().blocks()).anyMatch(b -> "Choice".equals(b.type()));
        assertThat(after.state()).isEqualTo("PROPOSING");
    }

    @Test
    void 确认后建单_重复确认不再建单() {
        AssistantResponse start = orchestrator.start(ACTOR_ID, new StartRequest("帮我取个快递", Map.of()));
        AssistantResponse comparison = answerAllRounds(start);
        AssistantResponse confirmation = orchestrator.select(ACTOR_ID, comparison.sessionId(), "now");

        assertThat(confirmation.card().kind()).isEqualTo("confirmation");
        assertThat(confirmation.card().token().value()).isNotBlank();
        assertThat(confirmation.state()).isEqualTo("AWAITING_CONFIRMATION");

        AssistantResponse created = orchestrator.confirm(
                ACTOR_ID, confirmation.sessionId(), confirmation.card().token().value(), "idem-1");
        assertThat(created.outcome()).isEqualTo("OK");
        assertThat(created.taskId()).isEqualTo(99L);
        assertThat(created.card().kind()).isEqualTo("progress");
        assertThat(created.state()).isEqualTo("CREATED");
        verify(taskCommands, times(1)).createTask(any(), any());

        AssistantResponse replay = orchestrator.confirm(
                ACTOR_ID, confirmation.sessionId(), confirmation.card().token().value(), "idem-1");
        assertThat(replay.outcome()).isEqualTo("OK");
        assertThat(replay.taskId()).isEqualTo(99L);
        verify(taskCommands, times(1)).createTask(any(), any());
    }

    @Test
    void 改过内容之后旧确认卡失效() {
        AssistantResponse start = orchestrator.start(
                ACTOR_ID, new StartRequest("今晚九点去北门菜鸟驿站帮我取3个快递，预算8元", Map.of()));
        assertThat(start.card().kind()).isEqualTo("comparison");

        AssistantResponse confirmation = orchestrator.select(ACTOR_ID, start.sessionId(), "now");
        String oldToken = confirmation.card().token().value();

        // 改完字段回到 PROPOSING，直接用旧令牌确认会被状态机拒绝（409）；
        // 重新 select 签发新令牌后，旧令牌也已被撤销，无法再用于建单。
        AssistantResponse changed = orchestrator.answer(ACTOR_ID, start.sessionId(),
                new AnswerRequest(List.of(new AnswerRequest.AnswerInput("rewardAmount", 9))));
        assertThat(changed.card().kind()).isEqualTo("comparison");
        assertThat(changed.state()).isEqualTo("PROPOSING");

        assertThatThrownBy(() -> orchestrator.confirm(ACTOR_ID, start.sessionId(), oldToken, "idem-old"))
                .isInstanceOf(AssistantException.class)
                .extracting("status")
                .isEqualTo(409);

        AssistantResponse refreshed = orchestrator.select(ACTOR_ID, start.sessionId(), "now");
        assertThat(refreshed.card().token().value()).isNotEqualTo(oldToken);

        AssistantResponse denied = orchestrator.confirm(ACTOR_ID, start.sessionId(), oldToken, "idem-old");
        assertThat(denied.outcome()).isEqualTo("DENIED");
        verify(taskCommands, times(0)).createTask(anyLong(), any());
    }

    @Test
    void 模型不可用时降级但仍然能出卡片() {
        AgentOrchestrator degraded = build(AiFixture.properties("llm"));
        AssistantResponse response = degraded.start(ACTOR_ID, new StartRequest("帮我取个快递", Map.of()));
        assertThat(response.degraded()).isTrue();
        assertThat(response.modelMode()).isEqualTo("rule");
        assertThat(response.notes()).anyMatch(n -> n.contains("降级") || n.contains("规则基线"));
        assertThat(response.card()).isNotNull();
    }

    @Test
    void 流事件覆盖五种kind且序号连续() {
        AssistantResponse start = orchestrator.start(ACTOR_ID, new StartRequest("帮我取个快递", Map.of()));
        AssistantResponse comparison = answerAllRounds(start);
        AssistantResponse confirmation = orchestrator.select(ACTOR_ID, comparison.sessionId(), "now");
        orchestrator.confirm(
                ACTOR_ID, confirmation.sessionId(), confirmation.card().token().value(), "idem-stream");

        List<com.campusbridge.events.StreamEvent> stream =
                streamEvents.after(start.sessionId(), 0L);
        java.util.Set<String> kinds = new java.util.HashSet<>();
        for (int i = 0; i < stream.size(); i++) {
            kinds.add(stream.get(i).kind());
            assertThat(stream.get(i).sequence()).isEqualTo(i + 1L);
        }
        assertThat(kinds).contains(
                "text.delta", "schema.card", "tool.progress", "task.snapshot", "stream.end");
    }

    @Test
    void 目标里的长期偏好会写入个人记忆且重复确认不重复写() {
        AssistantResponse start = orchestrator.start(ACTOR_ID, new StartRequest(
                "今晚九点去北门菜鸟驿站帮我取3个快递，预算8元，希望以后还能联系同一个人", Map.of()));
        assertThat(start.card().kind()).isEqualTo("comparison");
        assertThat(start.notes()).anyMatch(n -> n.contains("个人记忆"));
        assertThat(start.card().blocks()).anyMatch(block -> "Choice".equals(block.type())
                && block.options().stream().map(ChoiceOption::id).toList().equals(List.of("now")));

        AssistantResponse confirmation = orchestrator.select(ACTOR_ID, start.sessionId(), "now");
        AssistantResponse created = orchestrator.confirm(
                ACTOR_ID, start.sessionId(), confirmation.card().token().value(), "idem-memory");
        assertThat(created.outcome()).isEqualTo("OK");
        assertThat(created.notes()).anyMatch(n -> n.contains("已记入个人记忆"));
        assertThat(memoryService.list(1)).hasSize(1);
        assertThat(memoryService.list(1).get(0).type()).isEqualTo(MemoryType.DECLARED);
        assertThat(memoryService.list(1).get(0).value()).contains("同一个人");

        orchestrator.confirm(ACTOR_ID, start.sessionId(), confirmation.card().token().value(), "idem-memory");
        assertThat(memoryService.list(1)).hasSize(1);

        AssistantResponse second = orchestrator.start(ACTOR_ID, new StartRequest("帮我取个快递", Map.of()));
        assertThat(second.notes()).anyMatch(n -> n.contains("我记得你之前说过"));
    }

    @Test
    void 忽略客户端伪造的requesterId与viewer并拒绝跨用户操作() {
        AssistantResponse start = orchestrator.start(ACTOR_ID, new StartRequest(
                "今晚九点去北门菜鸟驿站帮我取3个快递，预算8元",
                Map.of("requesterId", OTHER_ACTOR_ID, "viewer", "guest")));
        assertThat(start.card().kind()).isEqualTo("comparison");
        assertThat(start.card().blocks()).anyMatch(block -> "Choice".equals(block.type()));
        assertThat(start.card().actions()).extracting("actionId").contains("select");

        assertThatThrownBy(() -> orchestrator.view(OTHER_ACTOR_ID, start.sessionId()))
                .isInstanceOf(AssistantException.class)
                .extracting("status", "code")
                .containsExactly(403, "SESSION_FORBIDDEN");
        assertThatThrownBy(() -> orchestrator.select(OTHER_ACTOR_ID, start.sessionId(), "now"))
                .isInstanceOf(AssistantException.class)
                .extracting("status", "code")
                .containsExactly(403, "SESSION_FORBIDDEN");
    }

    @Test
    void 取消后废止令牌且拒绝后续动作_建单后拒绝重选与取消() {
        AssistantResponse start = orchestrator.start(
                ACTOR_ID, new StartRequest("今晚九点去北门菜鸟驿站帮我取3个快递，预算8元", Map.of()));
        AssistantResponse confirmation = orchestrator.select(ACTOR_ID, start.sessionId(), "now");
        String cancelledToken = confirmation.card().token().value();

        AssistantResponse cancelled = orchestrator.cancel(ACTOR_ID, start.sessionId(), "不想发了");
        assertThat(cancelled.state()).isEqualTo("CANCELLED");
        AssistantResponse cancelledAgain = orchestrator.cancel(ACTOR_ID, start.sessionId(), "重复取消");
        assertThat(cancelledAgain.state()).isEqualTo("CANCELLED");

        assertThatThrownBy(() -> orchestrator.confirm(ACTOR_ID, start.sessionId(), cancelledToken, "idem-c"))
                .isInstanceOf(AssistantException.class)
                .extracting("status", "code")
                .containsExactly(409, "SESSION_CANCELLED");
        assertThatThrownBy(() -> orchestrator.select(ACTOR_ID, start.sessionId(), "now"))
                .isInstanceOf(AssistantException.class)
                .extracting("status", "code")
                .containsExactly(409, "SESSION_CANCELLED");
        assertThatThrownBy(() -> orchestrator.answer(ACTOR_ID, start.sessionId(),
                new AnswerRequest(List.of(new AnswerRequest.AnswerInput("rewardAmount", 10)))))
                .isInstanceOf(AssistantException.class)
                .extracting("status", "code")
                .containsExactly(409, "SESSION_CANCELLED");

        AssistantResponse second = orchestrator.start(
                ACTOR_ID, new StartRequest("今晚九点去北门菜鸟驿站帮我取3个快递，预算8元", Map.of()));
        AssistantResponse secondConfirm = orchestrator.select(ACTOR_ID, second.sessionId(), "now");
        AssistantResponse created = orchestrator.confirm(
                ACTOR_ID, second.sessionId(), secondConfirm.card().token().value(), "idem-created");
        assertThat(created.state()).isEqualTo("CREATED");

        assertThatThrownBy(() -> orchestrator.select(ACTOR_ID, second.sessionId(), "now"))
                .isInstanceOf(AssistantException.class)
                .extracting("status", "code")
                .containsExactly(409, "ALREADY_CREATED");
        assertThatThrownBy(() -> orchestrator.cancel(ACTOR_ID, second.sessionId(), "cancel-after"))
                .isInstanceOf(AssistantException.class)
                .extracting("status", "code")
                .containsExactly(409, "ALREADY_CREATED");
    }

    @Test
    void 拒绝未支持的方案选项与空选项() {
        AssistantResponse start = orchestrator.start(
                ACTOR_ID, new StartRequest("今晚九点去北门菜鸟驿站帮我取3个快递，预算8元", Map.of()));

        for (String invalid : List.of("friend", "split", "scheduled", "same-person", "")) {
            assertThatThrownBy(() -> orchestrator.select(ACTOR_ID, start.sessionId(), invalid))
                    .isInstanceOf(AssistantException.class)
                    .extracting("status", "code")
                    .containsExactly(400, "INVALID_OPTION");
        }
        assertThatThrownBy(() -> orchestrator.select(ACTOR_ID, start.sessionId(), null))
                .isInstanceOf(AssistantException.class)
                .extracting("status", "code")
                .containsExactly(400, "INVALID_OPTION");
    }

    @Test
    void 四到五件任务不被拆单建议锁死且可顺利建单() {
        AssistantResponse start = orchestrator.start(
                ACTOR_ID, new StartRequest("今晚九点去北门菜鸟驿站帮我取4个快递，预算10元", Map.of()));
        assertThat(start.state()).isEqualTo("PROPOSING");
        assertThat(start.card().kind()).isEqualTo("comparison");
        assertThat(start.card().warnings()).anyMatch(w -> w.contains("4 件"));

        AssistantResponse answered = orchestrator.answer(ACTOR_ID, start.sessionId(),
                new AnswerRequest(List.of(new AnswerRequest.AnswerInput("itemCount", 5))));
        assertThat(answered.state()).isEqualTo("PROPOSING");
        assertThat(answered.card().warnings()).noneMatch(w -> w.contains("要不要拆成两单"));

        AssistantResponse confirmation = orchestrator.select(ACTOR_ID, start.sessionId(), "now");
        AssistantResponse created = orchestrator.confirm(
                ACTOR_ID, start.sessionId(), confirmation.card().token().value(), "idem-5items");
        assertThat(created.outcome()).isEqualTo("OK");
        assertThat(created.state()).isEqualTo("CREATED");
        assertThat(created.taskId()).isEqualTo(99L);
    }

    private AssistantResponse answerAllRounds(AssistantResponse start) {
        AssistantResponse current = start;
        for (int round = 0; round < 4 && "clarification".equals(current.card().kind()); round++) {
            List<AnswerRequest.AnswerInput> answers = new ArrayList<>();
            for (ClarificationQuestion question : current.unknowns()) {
                answers.add(new AnswerRequest.AnswerInput(question.field(), valueFor(question.field())));
            }
            current = orchestrator.answer(ACTOR_ID, current.sessionId(), new AnswerRequest(answers));
        }
        return current;
    }

    private Object valueFor(String field) {
        return switch (field) {
            case "deadline" -> "2026-11-05T21:00";
            case "location" -> "北门菜鸟驿站";
            case "rewardType" -> "CASH";
            case "rewardAmount" -> 8;
            case "rewardDescription" -> "请喝一杯咖啡";
            case "completionStandard" -> "放到一层货架并拍照确认完成";
            case "riskDisclosureConfirmed" -> true;
            case "itemCount" -> 3;
            case "title" -> "帮取快递到宿舍楼下";
            default -> "补充值";
        };
    }

    private AgentOrchestrator build(AiProperties properties) {
        ObjectMapper mapper = new ObjectMapper();
        RuleModelClient ruleClient = new RuleModelClient(AiFixture.CLOCK);
        OpenAiCompatibleClient llmClient = new OpenAiCompatibleClient(properties, mapper);
        FaultSwitch faultSwitch = new FaultSwitch(properties);
        ModelGateway modelGateway = new ModelGateway(
                properties,
                ruleClient,
                llmClient,
                events,
                new ModelRouter(properties),
                new ModelQuota(properties, AiFixture.CLOCK),
                new ModelCache(properties, AiFixture.CLOCK),
                faultSwitch);

        OntologyRegistry ontology = AiFixture.ontology();
        PolicyEngine policyEngine = AiFixture.policyEngine(ontology);
        TokenService tokenService = new TokenService(properties, AiFixture.CLOCK);
        ToolGateway toolGateway = new ToolGateway(
                tokenService, policyEngine, taskCommands, events, AiFixture.CLOCK, faultSwitch);
        return new AgentOrchestrator(
                modelGateway,
                new ClarificationPolicy(),
                new CardFactory(),
                policyEngine,
                tokenService,
                toolGateway,
                new SessionStore(),
                new SchemaValidator(),
                events,
                streamEvents,
                memoryService,
                AiFixture.CLOCK);
    }
}
