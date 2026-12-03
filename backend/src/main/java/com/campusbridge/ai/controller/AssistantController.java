package com.campusbridge.ai.controller;

import com.campusbridge.ai.agent.AgentActor;
import com.campusbridge.ai.agent.AgentIdentityPort;
import com.campusbridge.ai.agent.AgentOrchestrator;
import com.campusbridge.ai.agent.AgentSession;
import com.campusbridge.ai.agent.AssistantException;
import com.campusbridge.ai.agent.SessionStore;
import com.campusbridge.ai.agent.dto.AnswerRequest;
import com.campusbridge.ai.agent.dto.AssistantResponse;
import com.campusbridge.ai.agent.dto.ConfirmRequest;
import com.campusbridge.ai.agent.dto.SelectRequest;
import com.campusbridge.ai.agent.dto.StartRequest;
import com.campusbridge.ai.events.AiEvent;
import com.campusbridge.ai.events.EventRecorder;
import com.campusbridge.ai.ontology.OntologyRegistry;
import com.campusbridge.ai.schema.SchemaValidator;
import com.campusbridge.ai.schema.UiCard;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * M1 的四个入口。它们只做协议转换与最小认证薄层，不做业务判断：
 * 理解/追问/策略/工具全在各自组件里，这里能少一行就少一行。
 */
@RestController
@RequestMapping("/api")
public class AssistantController {

    private static final int MAX_EVENT_SCAN = 500;

    private final AgentOrchestrator orchestrator;
    private final OntologyRegistry ontology;
    private final SchemaValidator schemaValidator;
    private final EventRecorder events;
    private final SessionStore sessions;
    private final AgentIdentityPort currentUser;
    private final ObjectMapper objectMapper;

    public AssistantController(
            AgentOrchestrator orchestrator,
            OntologyRegistry ontology,
            SchemaValidator schemaValidator,
            EventRecorder events,
            SessionStore sessions,
            AgentIdentityPort currentUser,
            ObjectMapper objectMapper) {
        this.orchestrator = orchestrator;
        this.ontology = ontology;
        this.schemaValidator = schemaValidator;
        this.events = events;
        this.sessions = sessions;
        this.currentUser = currentUser;
        this.objectMapper = objectMapper;
    }

    /** 一句话进来：能发就出比较卡，不能发就出澄清卡。 */
    @PostMapping("/assistant")
    public AssistantResponse start(HttpServletRequest httpRequest, @RequestBody StartRequest request) {
        Long actorId = currentUser.requireActor(httpRequest).userId();
        return orchestrator.start(actorId, request);
    }

    @PostMapping("/assistant/sessions/{sessionId}/answers")
    public AssistantResponse answer(
            HttpServletRequest httpRequest,
            @PathVariable String sessionId,
            @RequestBody AnswerRequest request) {
        Long actorId = currentUser.requireActor(httpRequest).userId();
        return orchestrator.answer(actorId, sessionId, request);
    }

    @PostMapping("/assistant/sessions/{sessionId}/select")
    public AssistantResponse select(
            HttpServletRequest httpRequest,
            @PathVariable String sessionId,
            @RequestBody SelectRequest request) {
        Long actorId = currentUser.requireActor(httpRequest).userId();
        return orchestrator.select(actorId, sessionId, request == null ? null : request.optionId());
    }

    /** 确认：成功 200；被规则拦住 409，body 里带 ruleId 与原因，不是一句「失败了」。 */
    @PostMapping("/assistant/sessions/{sessionId}/confirm")
    public ResponseEntity<AssistantResponse> confirm(
            HttpServletRequest httpRequest,
            @PathVariable String sessionId,
            @RequestBody ConfirmRequest request) {
        AgentActor actor = currentUser.requireActor(httpRequest);
        AssistantResponse response = orchestrator.confirm(
                actor.userId(),
                actor.authorizationHeader(),
                sessionId,
                request == null ? null : request.token(),
                request == null ? null : request.idempotencyKey());
        HttpStatus status = "DENIED".equals(response.outcome())
                ? HttpStatus.CONFLICT
                : HttpStatus.OK;
        return ResponseEntity.status(status).body(response);
    }

    @GetMapping("/assistant/sessions/{sessionId}")
    public AssistantResponse view(HttpServletRequest httpRequest, @PathVariable String sessionId) {
        Long actorId = currentUser.requireActor(httpRequest).userId();
        return orchestrator.view(actorId, sessionId);
    }

    /** 用户撤销：只改会话状态，不产生业务事实。 */
    @PostMapping("/assistant/sessions/{sessionId}/cancel")
    public AssistantResponse cancel(
            HttpServletRequest httpRequest,
            @PathVariable String sessionId,
            @RequestBody(required = false) Map<String, Object> body) {
        Long actorId = currentUser.requireActor(httpRequest).userId();
        String reason = body == null || body.get("reason") == null
                ? null : String.valueOf(body.get("reason"));
        return orchestrator.cancel(actorId, sessionId, reason);
    }

    /** 本体输出：概念 / 关系 / 约束 + 硬指标计数，评审第一入口。 */
    @GetMapping("/ontology")
    public Map<String, Object> ontology() {
        Map<String, Object> result = new LinkedHashMap<>(ontology.summary());
        result.put("concepts", ontology.snapshot().concepts());
        result.put("relations", ontology.snapshot().relations());
        result.put("constraints", ontology.snapshot().constraints());
        return result;
    }

    /** 现场改完 JSON 后调用：不重启就把新约束装进去。 */
    @PostMapping("/ontology/reload")
    public Map<String, Object> reloadOntology(HttpServletRequest httpRequest) {
        currentUser.requireActor(httpRequest);
        ontology.reload();
        Map<String, Object> result = new LinkedHashMap<>(ontology.summary());
        result.put("reloaded", true);
        return result;
    }

    /** 把卡片丢给校验器：非白名单组件、绑定不存在的字段都会在这里被拒。 */
    @PostMapping("/schema/validate")
    public Map<String, Object> validateSchema(@RequestBody Map<String, Object> body) {
        Map<String, Object> result = new LinkedHashMap<>();
        try {
            UiCard card = objectMapper.convertValue(body, UiCard.class);
            SchemaValidator.SchemaValidation validation = schemaValidator.validate(card);
            result.put("valid", validation.valid());
            result.put("errors", validation.errors());
        } catch (IllegalArgumentException e) {
            result.put("valid", false);
            result.put("errors", List.of("卡片结构无法解析（未声明字段一律拒绝）：" + e.getMessage()));
        }
        return result;
    }

    @GetMapping("/events")
    public List<AiEvent> events(
            HttpServletRequest httpRequest,
            @RequestParam(required = false) String sessionId,
            @RequestParam(required = false) String traceId,
            @RequestParam(defaultValue = "50") int limit) {
        Long actorId = currentUser.requireActor(httpRequest).userId();
        int safeLimit = Math.min(Math.max(limit, 1), 200);
        List<AiEvent> matched;
        if (sessionId != null && !sessionId.isBlank()) {
            AgentSession session = sessions.get(sessionId);
            if (!actorId.equals(session.requesterId())) {
                throw new AssistantException(403, "SESSION_FORBIDDEN", "无权操作他人会话");
            }
            List<AiEvent> sessionEvents = events.bySession(sessionId);
            if (traceId != null && !traceId.isBlank()) {
                matched = sessionEvents.stream()
                        .filter(event -> traceId.equals(event.traceId()))
                        .toList();
            } else {
                matched = sessionEvents;
            }
        } else if (traceId != null && !traceId.isBlank()) {
            matched = events.byTrace(traceId).stream()
                    .filter(event -> sessions.isOwnedBy(event.sessionId(), actorId))
                    .toList();
        } else {
            matched = events.recent(MAX_EVENT_SCAN).stream()
                    .filter(event -> sessions.isOwnedBy(event.sessionId(), actorId))
                    .toList();
        }
        return matched.size() > safeLimit ? matched.subList(0, safeLimit) : matched;
    }
}
