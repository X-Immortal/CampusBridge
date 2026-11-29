package com.campusbridge.ai;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** M3：客户端传入的 trace_id 要能一路串到 /api/events。 */
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:campusbridge_trace;MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1"
})
@AutoConfigureMockMvc
@ActiveProfiles("demo")
class TraceIdIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper json;

    @Test
    void clientTraceIdReachesEventsEndpoint() throws Exception {
        MvcResult loginResult = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"username":"demo_student","password":"password"}
                                """))
                .andExpect(status().isOk())
                .andReturn();
        String token = json.readTree(loginResult.getResponse().getContentAsString(StandardCharsets.UTF_8))
                .path("data").path("token").asText();
        assertThat(token).isNotBlank();
        String authHeader = "Bearer " + token;

        String traceId = "tr-app-" + UUID.randomUUID().toString().substring(0, 8);
        String goal = "今晚九点去北门菜鸟驿站帮我取3个快递，预算8元";

        mockMvc.perform(post("/api/assistant")
                        .header(HttpHeaders.AUTHORIZATION, authHeader)
                        .header("X-Trace-Id", traceId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"goal":"%s","context":{"traceId":"%s"}}
                                """.formatted(goal, traceId)))
                .andExpect(status().isOk())
                .andExpect(header().string("X-Trace-Id", traceId))
                .andExpect(jsonPath("$.traceId").value(traceId));

        MvcResult result = mockMvc.perform(get("/api/events")
                        .header(HttpHeaders.AUTHORIZATION, authHeader)
                        .param("traceId", traceId))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode events = json.readTree(result.getResponse().getContentAsString(StandardCharsets.UTF_8));

        assertThat(events.isArray()).isTrue();
        assertThat(events.size()).isGreaterThanOrEqualTo(2);
        List<String> types = new ArrayList<>();
        for (JsonNode event : events) {
            assertThat(event.path("traceId").asText()).isEqualTo(traceId);
            types.add(event.path("type").asText());
        }
        assertThat(types).contains("session.started", "understanding.applied");
    }
}
