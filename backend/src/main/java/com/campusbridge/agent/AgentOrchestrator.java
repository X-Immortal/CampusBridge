package com.campusbridge.agent;

import com.campusbridge.agent.dto.AnswerRequest;
import com.campusbridge.agent.dto.AssistantResponse;
import com.campusbridge.agent.dto.StartRequest;
import com.campusbridge.domain.ClarificationQuestion;
import com.campusbridge.domain.DraftField;
import com.campusbridge.domain.TaskDraft;
import com.campusbridge.events.EventRecorder;
import com.campusbridge.events.StreamEventLog;
import com.campusbridge.gateway.model.ModelGateway;
import com.campusbridge.gateway.model.ModelResult;
import com.campusbridge.gateway.model.ModelUnderstanding;
import com.campusbridge.memory.MemoryService;
import com.campusbridge.memory.MemoryType;
import com.campusbridge.memory.PersonalMemory;
import com.campusbridge.policy.ConstraintEvaluators;
import com.campusbridge.policy.PolicyContext;
import com.campusbridge.policy.PolicyEngine;
import com.campusbridge.policy.PolicyResult;
import com.campusbridge.policy.PolicyViolation;
import com.campusbridge.schema.CardFactory;
import com.campusbridge.schema.CardProjector;
import com.campusbridge.schema.ChoiceOption;
import com.campusbridge.schema.SchemaValidator;
import com.campusbridge.schema.TokenView;
import com.campusbridge.schema.UiCard;
import com.campusbridge.tool.ConfirmToken;
import com.campusbridge.tool.TokenService;
import com.campusbridge.tool.ToolGateway;
import com.campusbridge.tool.ToolResult;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Agent Orchestrator：理解 → 澄清 → 提案 → 确认 → 工具执行。
 *
 * <p>它本身不做业务判断：理解交给 {@link ModelGateway}，问什么交给 {@link ClarificationPolicy}，
 * 能不能执行交给 {@link ToolGateway}。它只负责把这几步串成一条可演示、可解释的链路，
 * 并在每一步留下事件。</p>
 */
@Component
public class AgentOrchestrator {

    private final ModelGateway modelGateway;
    private final ClarificationPolicy clarificationPolicy;
    private final CardFactory cardFactory;
    private final PolicyEngine policyEngine;
    private final TokenService tokenService;
    private final ToolGateway toolGateway;
    private final SessionStore sessions;
    private final SchemaValidator schemaValidator;
    private final EventRecorder events;
    private final StreamEventLog streamEvents;
    private final MemoryService memoryService;
    private final Clock clock;

    public AgentOrchestrator(
            ModelGateway modelGateway,
            ClarificationPolicy clarificationPolicy,
            CardFactory cardFactory,
            PolicyEngine policyEngine,
            TokenService tokenService,
            ToolGateway toolGateway,
            SessionStore sessions,
            SchemaValidator schemaValidator,
            EventRecorder events,
            StreamEventLog streamEvents,
            MemoryService memoryService,
            Clock clock) {
        this.modelGateway = modelGateway;
        this.clarificationPolicy = clarificationPolicy;
        this.cardFactory = cardFactory;
        this.policyEngine = policyEngine;
        this.tokenService = tokenService;
        this.toolGateway = toolGateway;
        this.sessions = sessions;
        this.schemaValidator = schemaValidator;
        this.events = events;
        this.streamEvents = streamEvents;
        this.memoryService = memoryService;
        this.clock = clock;
    }

    // ---- 1. 理解 -------------------------------------------------------------

    public AssistantResponse start(Long actorId, StartRequest request) {
        if (actorId == null) {
            throw new AssistantException(401, "UNAUTHORIZED", "请先登录后再使用助手");
        }
        if (request == null || request.goal() == null || request.goal().isBlank()) {
            throw new AssistantException(400, "GOAL_REQUIRED", "请先说说你想做什么");
        }
        Map<String, Object> rawContext = request.context() == null ? Map.of() : request.context();
        Map<String, Object> modelContext = new LinkedHashMap<>(rawContext);
        modelContext.remove("viewer");
        modelContext.put("requesterId", actorId);
        String traceId = rawContext.get("traceId") == null
                ? "tr-" + shortId()
                : String.valueOf(rawContext.get("traceId"));

        AgentSession session = new AgentSession(
                "s-" + shortId(), traceId, actorId, clock.instant());
        session.draft().put(DraftField.GOAL, request.goal().trim(), TaskDraft.Source.USER);
        session.setPreferSamePerson(prefersSamePerson(request.goal()));
        sessions.save(session);
        List<PersonalMemory> memories = memoryService.list(actorId);
        events.record("session.started", traceId, session.id(), Map.of(
                "requesterId", String.valueOf(actorId),
                "goalLength", request.goal().length(),
                "memoryCount", memories.size()));

        ModelResult modelResult = modelGateway.understand(request.goal(), modelContext, traceId, session.id());
        applyUnderstanding(session, modelResult);
        ensureTitle(session);
        events.record("understanding.applied", traceId, session.id(), Map.of(
                "mode", modelResult.mode(),
                "degraded", modelResult.degraded(),
                "slotCount", session.draft().filledKeys().size(),
                "declaredCount", modelResult.understanding().declaredFields().size(),
                "memoryCount", memories.size()));

        List<String> notes = new ArrayList<>(modelResult.notes());
        if (!memories.isEmpty()) {
            List<String> recalled = new ArrayList<>();
            for (PersonalMemory memory : memories) {
                if (recalled.size() == 2) {
                    break;
                }
                recalled.add(memory.value());
            }
            notes.add("我记得你之前说过：" + String.join("；", recalled)
                    + (memories.size() > 2 ? " 等 " + memories.size() + " 条" : ""));
        }
        if (session.preferSamePerson()) {
            notes.add("你在目标里说希望以后联系同一个人；确认建单后会记入个人记忆（可撤回）");
        }
        return emit(session, advance(session, modelResult.mode(), notes));
    }

    private void applyUnderstanding(AgentSession session, ModelResult modelResult) {
        ModelUnderstanding understanding = modelResult.understanding();
        TaskDraft draft = session.draft();
        understanding.slots().forEach((key, value) -> {
            if (DraftField.GOAL.key().equals(key)) {
                return;
            }
            DraftField field = DraftField.byKey(key);
            if (field == null) {
                return;
            }
            TaskDraft.Source source = understanding.declaredFields().contains(key)
                    ? TaskDraft.Source.USER
                    : TaskDraft.Source.INFERRED;
            draft.putIfAbsent(field, value, source);
        });
        session.setIntent(understanding.intent());
        session.setConfidence(understanding.confidence());
        session.setAssumptions(understanding.assumptions());
        session.setModelMode(modelResult.mode());
        session.setDegraded(modelResult.degraded());
    }

    // ---- 2. 澄清 -------------------------------------------------------------

    public AssistantResponse answer(Long actorId, String sessionId, AnswerRequest request) {
        AgentSession session = requireOwnedSession(sessionId, actorId);
        synchronized (session) {
            if (AgentSession.CREATED.equals(session.state())) {
                throw new AssistantException(409, "ALREADY_CREATED", "这个会话已经建过单了，改内容请新建一次");
            }
            if (AgentSession.CANCELLED.equals(session.state())) {
                throw new AssistantException(409, "SESSION_CANCELLED", "这个会话已经取消，不能继续修改");
            }
            if (request == null || request.answers() == null || request.answers().isEmpty()) {
                throw new AssistantException(400, "ANSWERS_REQUIRED", "没有收到任何回答");
            }
            for (AnswerRequest.AnswerInput input : request.answers()) {
                DraftField field = DraftField.byKey(input.field());
                if (field == null) {
                    events.record("answer.rejected", session.traceId(), session.id(),
                            Map.of("field", String.valueOf(input.field()), "reason", "unknown-field"));
                    continue;
                }
                session.draft().answer(field, input.value());
                if (input.value() != null && prefersSamePerson(String.valueOf(input.value()))) {
                    session.setPreferSamePerson(true);
                }
                events.record("clarify.answered", session.traceId(), session.id(),
                        Map.of("field", field.key()));
            }
            return emit(session, advance(session, session.modelMode(), List.of()));
        }
    }

    // ---- 3. 提案 -------------------------------------------------------------

    public AssistantResponse select(Long actorId, String sessionId, String optionId) {
        AgentSession session = requireOwnedSession(sessionId, actorId);
        synchronized (session) {
            if (AgentSession.CREATED.equals(session.state())) {
                throw new AssistantException(409, "ALREADY_CREATED", "这个会话已经建过单了，不能再重选方案");
            }
            if (AgentSession.CANCELLED.equals(session.state())) {
                throw new AssistantException(409, "SESSION_CANCELLED", "这个会话已经取消，不能再选择方案");
            }
            List<ClarificationQuestion> blocking = clarificationPolicy.blockingQuestionsFor(session.draft());
            if (!blocking.isEmpty()) {
                throw new AssistantException(409, "STILL_CLARIFYING",
                        "还有 " + blocking.size() + " 个问题没回答，先补全再选方案");
            }
            List<ChoiceOption> options = optionsFor(session);
            if (optionId == null || optionId.isBlank()
                    || options.stream().noneMatch(option -> option.id().equals(optionId))) {
                throw new AssistantException(400, "INVALID_OPTION",
                        "不支持的方案选项：" + (optionId == null ? "" : optionId));
            }
            session.setSelectedOptionId(optionId);
            ensureTitle(session);
            tokenService.revokeSession(session.id());
            String digest = cardFactory.digestOf(session.draft());
            ConfirmToken token = tokenService.issue(
                    session.id(), "createTask", session.draft().version(), digest);
            session.setTokenValue(token.value());
            session.setState(AgentSession.AWAITING_CONFIRMATION);

            PolicyResult preview = policyEngine.evaluate(
                    session.draft(), PolicyContext.understand(LocalDateTime.now(clock)));
            UiCard card = cardFactory.confirmation(
                    session.nextCardId(),
                    session.id(),
                    session.draft().version(),
                    session.draft(),
                    digest,
                    new TokenView(token.value(), token.expiresAt().toString(), token.nonce(), digest),
                    preview.messages(),
                    session.modelMode());
            events.record("confirmation.issued", session.traceId(), session.id(), Map.of(
                    "option", session.selectedOptionId(),
                    "taskVersion", session.draft().version(),
                    "paramDigest", digest));
            return emit(session, respond(session, card, List.of(), List.of()));
        }
    }

    // ---- 4. 确认 → 执行 ------------------------------------------------------

    public AssistantResponse confirm(
            Long actorId, String sessionId, String tokenValue, String idempotencyKey) {
        AgentSession session = requireOwnedSession(sessionId, actorId);
        synchronized (session) {
            if (AgentSession.CANCELLED.equals(session.state())) {
                throw new AssistantException(409, "SESSION_CANCELLED", "这个会话已经取消，不能确认发布");
            }
            if (AgentSession.CREATED.equals(session.state())) {
                ToolResult replayResult = toolGateway.execute(
                        session.id(), session.requesterId(), session.draft(),
                        tokenValue, idempotencyKey, session.traceId());
                if (replayResult.ok() && session.taskId() != null) {
                    events.record("confirm.replay", session.traceId(), session.id(),
                            Map.of("taskId", String.valueOf(session.taskId())));
                    UiCard card = progressCard(session, "已发布", "done",
                            "这次任务早前已经建好了，没有重复建单。");
                    return emit(session, respond(session, card, List.of(),
                            List.of("本次是重复确认，未产生新事实")));
                }
                throw new AssistantException(409, "ALREADY_CREATED",
                        replayResult.message() == null ? "这个会话已经建过单了" : replayResult.message());
            }
            if (!AgentSession.AWAITING_CONFIRMATION.equals(session.state())) {
                throw new AssistantException(409, "INVALID_SESSION_STATE",
                        "当前会话状态为 " + session.state() + "，请先选择方案生成确认卡");
            }

            events.record("confirm.requested", session.traceId(), session.id(),
                    Map.of("taskVersion", session.draft().version()));
            streamEvents.append(session.id(), "tool.progress", Map.of(
                    "toolName", "createTask",
                    "status", "started",
                    "progress", 0,
                    "message", "正在创建任务"));

            ToolResult result = toolGateway.execute(
                    session.id(), session.requesterId(), session.draft(),
                    tokenValue, idempotencyKey, session.traceId());
            streamEvents.append(session.id(), "tool.progress", Map.of(
                    "toolName", "createTask",
                    "status", result.ok() ? "done" : "failed",
                    "progress", 1,
                    "message", result.message() == null ? "" : result.message()));

            if (result.ok()) {
                session.setTaskId(result.taskId());
                session.setState(AgentSession.CREATED);
                UiCard card = progressCard(session, "已发布", "done",
                        result.replay() ? "幂等命中：这是同一张卡重复提交，订单只有一张。" : "任务已写入业务库。");
                List<String> notes = new ArrayList<>();
                notes.add(result.message());
                boolean memoryWritten = false;
                if (session.preferSamePerson() && !result.replay()) {
                    PersonalMemory memory = memoryService.addIfAbsent(
                            session.requesterId(), MemoryType.DECLARED,
                            "希望以后联系同一个人（来自任务目标）");
                    notes.add("已记入个人记忆：" + memory.value() + "（可在个人记忆里撤回）");
                    memoryWritten = true;
                }
                Map<String, Object> payload = new LinkedHashMap<>();
                payload.put("taskId", String.valueOf(result.taskId()));
                payload.put("replay", result.replay());
                payload.put("memoryWritten", memoryWritten);
                events.record("task.created", session.traceId(), session.id(), payload);
                return emit(session, respond(session, card, List.of(), notes));
            }

            session.setState(AgentSession.AWAITING_CONFIRMATION);
            List<PolicyViolation> violations = result.violations();
            List<String> warnings = violations.isEmpty()
                    ? List.of(result.message())
                    : violations.stream().map(v -> v.ruleId() + "：" + v.message()).toList();
            UiCard card = rebuildConfirmation(session, warnings);
            return emit(session, respond(session, card, violations, "DENIED", List.of(result.message())));
        }
    }

    // ---- 5. 查询 -------------------------------------------------------------

    public AssistantResponse view(Long actorId, String sessionId) {
        AgentSession session = requireOwnedSession(sessionId, actorId);
        return respond(session, session.lastCard(), List.of(), List.of());
    }

    // ---- 6. 撤销 -------------------------------------------------------------

    /** 用户放弃：什么都不写库，只留下一条「取消」事件。撤销与取消在 2.0 里是清楚分开的两件事。 */
    public AssistantResponse cancel(Long actorId, String sessionId, String reason) {
        AgentSession session = requireOwnedSession(sessionId, actorId);
        synchronized (session) {
            if (AgentSession.CREATED.equals(session.state())) {
                throw new AssistantException(409, "ALREADY_CREATED",
                        "任务已经建好了，撤销请走订单取消流程，不要在这里取消");
            }
            tokenService.revokeSession(session.id());
            session.setTokenValue(null);
            if (AgentSession.CANCELLED.equals(session.state())) {
                UiCard terminalCard = session.lastCard() != null
                        ? session.lastCard()
                        : cardFactory.progress(
                                session.nextCardId(), session.id(), session.draft().version(), null,
                                session.draft().version(), "已取消", "done",
                                reason == null ? "这个会话已经取消" : reason, session.modelMode());
                return respond(session, terminalCard, List.of(), "OK",
                        List.of("会话已处于取消状态，没有产生任何业务事实"));
            }
            session.setState(AgentSession.CANCELLED);
            events.record("session.cancelled", session.traceId(), session.id(),
                    Map.of("reason", reason == null ? "user-cancel" : reason));
            UiCard card = cardFactory.progress(
                    session.nextCardId(), session.id(), session.draft().version(), null,
                    session.draft().version(), "已取消", "done",
                    reason == null ? "你取消了这次发布" : reason, session.modelMode());
            return emit(session, respond(session, card, List.of(), "OK", List.of("没有产生任何业务事实")));
        }
    }

    // ---- internals -----------------------------------------------------------

    private AgentSession requireOwnedSession(String sessionId, Long actorId) {
        AgentSession session = sessions.get(sessionId);
        if (actorId == null || !actorId.equals(session.requesterId())) {
            throw new AssistantException(403, "SESSION_FORBIDDEN", "无权操作他人会话");
        }
        return session;
    }

    private AssistantResponse advance(AgentSession session, String generatedBy, List<String> notes) {
        TaskDraft draft = session.draft();
        List<ClarificationQuestion> questions = clarificationPolicy.questionsFor(draft);
        List<ClarificationQuestion> blocking = questions.stream()
                .filter(ClarificationQuestion::blocksAction)
                .toList();
        List<ClarificationQuestion> advisories = questions.stream()
                .filter(question -> !question.blocksAction())
                .toList();
        session.setQuestions(blocking);

        PolicyResult preview = policyEngine.evaluate(draft, PolicyContext.understand(LocalDateTime.now(clock)));
        List<String> warnings = preview.messages();

        UiCard card;
        if (!blocking.isEmpty()) {
            session.setState(AgentSession.CLARIFYING);
            card = cardFactory.clarification(
                    session.nextCardId(), session.id(), draft.version(), blocking,
                    warnings.stream().filter(w -> !w.startsWith("K03")).toList(),
                    generatedBy);
            events.record("clarify.asked", session.traceId(), session.id(), Map.of(
                    "fields", blocking.stream().map(ClarificationQuestion::field).toList()));
        } else {
            ensureTitle(session);
            session.setState(AgentSession.PROPOSING);
            List<String> comparisonWarnings = new ArrayList<>(warnings);
            for (ClarificationQuestion advisory : advisories) {
                comparisonWarnings.add("建议：" + advisory.question() + "（" + advisory.reason() + "）");
            }
            card = cardFactory.comparison(
                    session.nextCardId(), session.id(), draft.version(), draft,
                    optionsFor(session), comparisonWarnings, generatedBy);
        }
        List<String> merged = new ArrayList<>(notes);
        if (session.degraded()) {
            merged.add("模型降级：本次理解使用规则基线（degraded=true）");
        }
        return respond(session, card, List.of(), merged);
    }

    /**
     * 把一次同步响应投影成流事件：卡片 +（可选）任务快照 + 结束。
     *
     * <p>流是只读投影，不产生业务事实；{@link #view(String)} 不调用它，
     * 避免「打开会话」被当成一次新动作重复推送。</p>
     */
    private AssistantResponse emit(AgentSession session, AssistantResponse response) {
        if (streamEvents.hasEnded(session.id())) {
            // 流已经收尾：重复确认、再次查看都不该往旧流里追加事件
            return response;
        }
        if (response.card() != null) {
            streamEvents.append(session.id(), "text.delta",
                    Map.of("text", assistantText(response.card().kind())));
            streamEvents.append(session.id(), "schema.card", Map.of("card", response.card()));
        }
        if (response.taskId() != null) {
            streamEvents.append(session.id(), "task.snapshot", Map.of(
                    "taskId", response.taskId(),
                    "taskStatus", "OPEN",
                    "taskVersion", session.draft().version()));
        }
        String reason = "done";
        if (AgentSession.CANCELLED.equals(session.state())) {
            reason = "cancelled";
        }
        // 只有会话真正收尾（建单成功 / 用户撤销）才发 stream.end；
        // 澄清、比较、待确认都保持流打开，等下一次动作继续推。
        boolean terminal = AgentSession.CREATED.equals(session.state())
                || AgentSession.CANCELLED.equals(session.state());
        if (terminal && !streamEvents.hasEnded(session.id())) {
            streamEvents.append(session.id(), "stream.end", Map.of("reason", reason));
        }
        return response;
    }

    /** 流里的助理气泡文案：按卡片类型给一句人话，客户端不用猜。 */
    private String assistantText(String cardKind) {
        if ("clarification".equals(cardKind)) {
            return "还差几项信息，先补全再发布。";
        }
        if ("comparison".equals(cardKind)) {
            return "信息齐了，给你几个方案选。";
        }
        if ("confirmation".equals(cardKind)) {
            return "方案已锁定，请确认后才会写库。";
        }
        if ("progress".equals(cardKind)) {
            return "正在执行，稍等。";
        }
        return "正在处理。";
    }

    private List<ChoiceOption> optionsFor(AgentSession session) {
        String detail = session.preferSamePerson()
                ? "发布到校园大厅等待接单；你提到希望以后联系同一个人，确认建单后会记入个人记忆"
                : "发布到校园大厅，面向认证同学开放接单";
        return List.of(new ChoiceOption("now", "立即发布", detail));
    }

    private UiCard rebuildConfirmation(AgentSession session, List<String> warnings) {
        String digest = cardFactory.digestOf(session.draft());
        ConfirmToken token = tokenService.issue(
                session.id(), "createTask", session.draft().version(), digest);
        session.setTokenValue(token.value());
        return cardFactory.confirmation(
                session.nextCardId(), session.id(), session.draft().version(), session.draft(),
                digest,
                new TokenView(token.value(), token.expiresAt().toString(), token.nonce(), digest),
                warnings, session.modelMode());
    }

    private UiCard progressCard(AgentSession session, String step, String state, String detail) {
        return cardFactory.progress(
                session.nextCardId(), session.id(), session.draft().version(),
                session.taskId(), session.draft().version(), step, state, detail,
                session.modelMode());
    }

    private AssistantResponse respond(
            AgentSession session, UiCard card, List<PolicyViolation> violations, List<String> notes) {
        return respond(session, card, violations, "OK", notes);
    }

    private AssistantResponse respond(
            AgentSession session, UiCard card, List<PolicyViolation> violations,
            String outcome, List<String> notes) {
        UiCard responseCard = card;
        if (card != null) {
            // 先按查看者投影（裁掉不该出现的动作/输入块），再走白名单校验。
            UiCard projected = CardProjector.project(card, session.viewer());
            SchemaValidator.SchemaValidation validation = schemaValidator.validate(projected);
            if (!validation.valid()) {
                throw new AssistantException(500, "SCHEMA_INVALID",
                        "卡片没通过校验：" + String.join("；", validation.errors()));
            }
            session.setLastCard(projected);
            responseCard = projected;
        }
        sessions.save(session);
        Map<String, Object> understanding = new LinkedHashMap<>();
        understanding.put("intent", session.intent());
        understanding.put("confidence", session.confidence());
        understanding.put("slots", session.draft().slots());
        return new AssistantResponse(
                session.id(),
                session.traceId(),
                session.state(),
                session.intent(),
                understanding,
                session.questions(),
                session.assumptions(),
                session.modelMode(),
                session.degraded(),
                session.taskId(),
                responseCard,
                violations,
                outcome,
                notes);
    }

    /**
     * 1.0 业务层要求 title；LLM 可能只给槽位、不给标题。用目标原话兜底，并标成“系统推测”，
     * 避免确认时被业务层一句 “title is required” 打回；未授权共享宿舍号时绝不把房号截进标题。
     */
    private void ensureTitle(AgentSession session) {
        ensureTitle(session.draft());
    }

    static void ensureTitle(TaskDraft draft) {
        String existing = draft.text(DraftField.TITLE);
        if (existing != null && !existing.isBlank()) {
            return;
        }
        boolean shareDormRoom = Boolean.TRUE.equals(draft.flag(DraftField.SHARE_DORM_ROOM));
        String goal = draft.text(DraftField.GOAL);
        String title = goal == null ? "" : goal.trim();
        if (!shareDormRoom && ConstraintEvaluators.hasPreciseRoom(title)) {
            String redacted = ConstraintEvaluators.redactPreciseRoom(title);
            title = redacted.codePointCount(0, redacted.length()) >= 5
                    ? redacted
                    : buildSafePublicTitle(draft);
        }
        if (title.length() > 24) {
            title = title.substring(0, 24);
        }
        if (title.isBlank() || (!shareDormRoom && ConstraintEvaluators.hasPreciseRoom(title))) {
            title = buildSafePublicTitle(draft);
        }
        if (title.codePointCount(0, title.length()) < 5) {
            title = "校园互助任务";
        }
        draft.putIfAbsent(DraftField.TITLE, title, TaskDraft.Source.INFERRED);
    }

    private static String buildSafePublicTitle(TaskDraft draft) {
        String location = draft.text(DraftField.LOCATION);
        if (location != null && !Boolean.TRUE.equals(draft.flag(DraftField.SHARE_DORM_ROOM))) {
            location = ConstraintEvaluators.redactPreciseRoom(location);
        }
        Integer count = draft.integer(DraftField.ITEM_COUNT);
        StringBuilder builder = new StringBuilder(
                count != null && count > 0 ? "帮取" + count + "件物品" : "校园互助任务");
        if (location != null && !location.isBlank()) {
            builder.append("（").append(location.trim()).append("）");
        }
        String candidate = builder.toString();
        return candidate.length() > 24 ? candidate.substring(0, 24) : candidate;
    }

    /**
     * 目标里有没有「以后还找同一个人 / 下次还联系」这类长期偏好。
     *
     * <p>只在用户原话明确提到「同一个人」时才记，避免把「同一个快递点」误判成服务者偏好。</p>
     */
    static boolean prefersSamePerson(String goal) {
        if (goal == null || goal.isBlank()) {
            return false;
        }
        String text = goal.replaceAll("\\s+", "");
        if (text.contains("同一个人") || text.contains("同一位") || text.contains("同一个同学")) {
            return true;
        }
        return text.matches(".*(以后|下次|之后|往后).{0,12}(还|再).{0,6}(找|联系|约|用).*");
    }

    private String shortId() {
        return UUID.randomUUID().toString().replace("-", "").substring(0, 10);
    }
}
