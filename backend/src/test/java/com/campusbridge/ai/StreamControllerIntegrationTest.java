package com.campusbridge.ai;

import com.campusbridge.core.integration.AuthenticatedSessionFixture;
import com.campusbridge.ai.agent.AgentActor;
import com.campusbridge.ai.agent.AgentIdentityPort;
import com.campusbridge.ai.agent.AgentSession;
import com.campusbridge.ai.agent.AssistantException;
import com.campusbridge.ai.agent.SessionStore;
import com.campusbridge.ai.controller.StreamController;
import com.campusbridge.ai.events.StreamEventLog;
import com.campusbridge.core.account.mapper.UserMapper;
import com.campusbridge.core.account.entity.User;
import com.campusbridge.core.account.security.JwtTokenIssuer;
import com.campusbridge.core.account.enums.UserRole;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * GET /api/stream 的契约测试：鉴权与归属校验、只推 StreamEvent 信封、after 游标生效、stream.end 后收尾。
 * 不碰业务表，事件直接塞进 StreamEventLog。
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class StreamControllerIntegrationTest extends AuthenticatedSessionFixture {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private StreamEventLog events;

    @Autowired
    private SessionStore sessions;

    @Autowired
    private JwtTokenIssuer jwtUtil;

    @MockitoBean
    private UserMapper userMapper;

    private String ownerAuth;
    private String otherAuth;

    @BeforeEach
    void setUpUsers() {
        when(userMapper.selectSessionIdentity(1L)).thenReturn(activeUser(1L, "stream_owner"));
        when(userMapper.selectSessionIdentity(2L)).thenReturn(activeUser(2L, "stream_other"));
        ownerAuth = "Bearer " + jwtUtil.issueAccessToken(1L, UserRole.USER, SESSION);
        otherAuth = "Bearer " + jwtUtil.issueAccessToken(2L, UserRole.USER, SESSION);
    }

    @Test
    void replaysRecordedFramesAndClosesOnStreamEnd() throws Exception {
        String sessionId = "s-stream-" + UUID.randomUUID();
        sessions.save(new AgentSession(sessionId, "tr-stream-1", 1L, Instant.now()));
        events.append(sessionId, "schema.card", Map.of("card", Map.of("kind", "clarification")));
        events.append(sessionId, "text.delta", Map.of("text", "稍等"));
        events.append(sessionId, "stream.end", Map.of("reason", "done"));

        MvcResult result = mockMvc.perform(get("/api/stream")
                        .header(HttpHeaders.AUTHORIZATION, ownerAuth)
                        .param("sessionId", sessionId)
                        .param("after", "0"))
                .andExpect(status().isOk())
                .andExpect(request().asyncStarted())
                .andReturn();

        result.getAsyncResult(5_000L);
        String body = result.getResponse().getContentAsString(StandardCharsets.UTF_8);

        assertThat(result.getResponse().getContentType()).contains("text/event-stream");
        assertThat(body).contains("schema.card").contains("text.delta").contains("stream.end");
        assertThat(body).contains("\"sequence\":1").contains("\"sequence\":2").contains("\"sequence\":3");
    }

    @Test
    void afterCursorSkipsAlreadyRenderedEvents() throws Exception {
        String sessionId = "s-stream-" + UUID.randomUUID();
        sessions.save(new AgentSession(sessionId, "tr-stream-2", 1L, Instant.now()));
        events.append(sessionId, "text.delta", Map.of("text", "a"));
        events.append(sessionId, "text.delta", Map.of("text", "b"));
        events.append(sessionId, "stream.end", Map.of("reason", "done"));

        MvcResult result = mockMvc.perform(get("/api/stream")
                        .header(HttpHeaders.AUTHORIZATION, ownerAuth)
                        .param("sessionId", sessionId)
                        .param("after", "2"))
                .andExpect(status().isOk())
                .andExpect(request().asyncStarted())
                .andReturn();

        result.getAsyncResult(5_000L);
        String body = result.getResponse().getContentAsString(StandardCharsets.UTF_8);

        assertThat(body).doesNotContain("\"sequence\":1").doesNotContain("\"sequence\":2");
        assertThat(body).contains("\"sequence\":3").contains("stream.end");
    }

    @Test
    void rejectsAnonymousForbiddenAndMissingSession() throws Exception {
        String sessionId = "s-stream-" + UUID.randomUUID();
        sessions.save(new AgentSession(sessionId, "tr-stream-3", 1L, Instant.now()));

        mockMvc.perform(get("/api/stream")
                        .accept(MediaType.TEXT_EVENT_STREAM)
                        .param("sessionId", sessionId))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/stream")
                        .header(HttpHeaders.AUTHORIZATION, otherAuth)
                        .accept(MediaType.TEXT_EVENT_STREAM)
                        .param("sessionId", sessionId))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("SESSION_FORBIDDEN"));

        mockMvc.perform(get("/api/stream")
                        .header(HttpHeaders.AUTHORIZATION, ownerAuth)
                        .accept(MediaType.TEXT_EVENT_STREAM)
                        .param("sessionId", "s-not-exists"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("SESSION_NOT_FOUND"));
    }

    @Test
    void boundedPoolRejectsOverflowAndDisconnectCallbackStopsPolling() throws Exception {
        String s1 = "s-pool-1-" + UUID.randomUUID();
        String s2 = "s-pool-2-" + UUID.randomUUID();
        sessions.save(new AgentSession(s1, "tr-pool-1", 1L, Instant.now()));
        sessions.save(new AgentSession(s2, "tr-pool-2", 1L, Instant.now()));

        AgentIdentityPort resolver = mock(AgentIdentityPort.class);
        HttpServletRequest req = new MockHttpServletRequest();
        when(resolver.requireActor(req)).thenReturn(new AgentActor(1L, "Bearer test"));

        AtomicReference<Runnable> completionCallback = new AtomicReference<>();
        StreamController controller = new StreamController(
                events, sessions, resolver, new ObjectMapper(), 1) {
            @Override
            protected SseEmitter createEmitter(long timeoutMs) {
                return new SseEmitter(timeoutMs) {
                    @Override
                    public synchronized void onCompletion(Runnable callback) {
                        completionCallback.compareAndSet(null, callback);
                        super.onCompletion(callback);
                    }
                };
            }
        };

        try {
            controller.stream(req, s1, 0L);
            long deadline = System.currentTimeMillis() + 2_000L;
            while (controller.activeStreamCount() == 0 && System.currentTimeMillis() < deadline) {
                Thread.sleep(10L);
            }
            assertThat(controller.activeStreamCount()).isEqualTo(1);

            assertThatThrownBy(() -> controller.stream(req, s2, 0L))
                    .isInstanceOf(AssistantException.class)
                    .satisfies(ex -> {
                        AssistantException ae = (AssistantException) ex;
                        assertThat(ae.status()).isEqualTo(503);
                        assertThat(ae.code()).isEqualTo("STREAM_BUSY");
                    });

            assertThat(completionCallback.get()).isNotNull();
            completionCallback.get().run();

            deadline = System.currentTimeMillis() + 2_000L;
            while (controller.activeStreamCount() > 0 && System.currentTimeMillis() < deadline) {
                Thread.sleep(20L);
            }
            assertThat(controller.activeStreamCount()).isZero();
        } finally {
            controller.shutdown();
        }
    }

    private static User activeUser(Long id, String username) {
        User user = new User();
        user.setId(id);
        user.setEmail(username + "@example.test");
        user.setRole(UserRole.USER);
        user.setEnabled(1);
        return user;
    }
}
