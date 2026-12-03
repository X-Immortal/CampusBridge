package com.campusbridge.ai.tool;

import com.campusbridge.ai.config.AiProperties;
import com.campusbridge.ai.domain.DraftField;
import com.campusbridge.ai.domain.TaskDraft;
import com.campusbridge.ai.policy.ConstraintEvaluators;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.web.context.WebServerInitializedEvent;
import org.springframework.context.ApplicationListener;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * 通过 HTTP {@code POST /api/v1/tasks} 调用 1.0 业务后端建单，透传用户 Bearer 凭据与 trace 标识。
 */
@Component
public class HttpTaskCommandAdapter implements TaskCommandPort, ApplicationListener<WebServerInitializedEvent> {

    private static final String DEFAULT_CAMPUS = "主校区";
    private static final String TRACE_HEADER = "X-Trace-Id";
    private static final Set<String> VALID_CATEGORIES = Set.of("ERRAND", "AGENCY");
    private static final Set<String> VALID_REWARD_TYPES = Set.of("FREE", "POINTS", "CASH", "NEGOTIABLE");

    private final AiProperties properties;
    private final ObjectMapper objectMapper;
    private final RestClient restClient;
    private volatile int localPort;

    @Autowired
    public HttpTaskCommandAdapter(
            AiProperties properties,
            ObjectMapper objectMapper,
            RestClient.Builder restClientBuilder,
            @Value("${server.port:8081}") int serverPort) {
        this.properties = properties;
        this.objectMapper = objectMapper;
        this.localPort = serverPort > 0 ? serverPort : 8081;
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(Math.max(100, properties.getCore().getConnectTimeoutMs()));
        requestFactory.setReadTimeout(Math.max(100, properties.getCore().getReadTimeoutMs()));
        this.restClient = restClientBuilder.clone().requestFactory(requestFactory).build();
    }

    public HttpTaskCommandAdapter(
            AiProperties properties,
            ObjectMapper objectMapper,
            RestClient restClient,
            int localPort) {
        this.properties = properties;
        this.objectMapper = objectMapper;
        this.restClient = restClient;
        this.localPort = localPort;
    }

    @Override
    public void onApplicationEvent(WebServerInitializedEvent event) {
        String namespace = event.getApplicationContext().getServerNamespace();
        if (namespace == null || namespace.isEmpty()) {
            int port = event.getWebServer().getPort();
            if (port > 0) {
                this.localPort = port;
            }
        }
    }

    @Override
    public Long createTask(TaskDraft draft, String authorizationHeader, String traceId) {
        if (authorizationHeader == null || authorizationHeader.isBlank()) {
            throw new IllegalStateException("缺少用户认证凭据，无法调用业务建单接口");
        }
        Map<String, Object> body = buildCreateTaskPayload(draft);
        String url = resolveBaseUrl() + "/api/v1/tasks";
        try {
            RestClient.RequestBodySpec requestSpec = restClient.post()
                    .uri(url)
                    .contentType(MediaType.APPLICATION_JSON)
                    .header(HttpHeaders.AUTHORIZATION, authorizationHeader);
            if (traceId != null && !traceId.isBlank()) {
                requestSpec.header(TRACE_HEADER, traceId);
            }
            String responseBody = requestSpec.body(body).retrieve().body(String.class);
            if (responseBody == null || responseBody.isBlank()) {
                throw new IllegalStateException("业务建单接口返回空响应");
            }
            JsonNode root = objectMapper.readTree(responseBody);
            long taskId = root.path("data").path("id").asLong(-1L);
            if (taskId <= 0) {
                throw new IllegalStateException("业务建单接口未返回有效任务编号");
            }
            return taskId;
        } catch (RestClientResponseException ex) {
            throw new IllegalStateException(extractErrorMessage(ex), ex);
        } catch (ResourceAccessException | JsonProcessingException ex) {
            throw new IllegalStateException("调用业务建单接口失败：" + ex.getMessage(), ex);
        }
    }

    Map<String, Object> buildCreateTaskPayload(TaskDraft draft) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("category", categoryOf(draft.text(DraftField.CATEGORY)));
        payload.put("title", draft.text(DraftField.TITLE));
        payload.put("description", description(draft));
        payload.put("campus", valueOr(draft.text(DraftField.CAMPUS), DEFAULT_CAMPUS));
        payload.put("location", draft.text(DraftField.LOCATION));
        payload.put("deliveryLocation", draft.text(DraftField.DELIVERY_LOCATION));
        LocalDateTime deadline = draft.dateTime(DraftField.DEADLINE);
        payload.put("deadline", deadline == null ? null : deadline.toString());
        payload.put("rewardType", rewardTypeOf(draft.text(DraftField.REWARD_TYPE)));
        payload.put("rewardDescription", draft.text(DraftField.REWARD_DESCRIPTION));
        payload.put("rewardAmount", draft.integer(DraftField.REWARD_AMOUNT));
        payload.put("completionStandard", draft.text(DraftField.COMPLETION_STANDARD));
        payload.put("requiresProof", flagOr(draft.flag(DraftField.REQUIRES_PROOF), true));
        payload.put("onlyInAppContact", flagOr(draft.flag(DraftField.ONLY_IN_APP_CONTACT), true));
        payload.put("allowOfflineContact", flagOr(draft.flag(DraftField.ALLOW_OFFLINE_CONTACT), false));
        payload.put("isInstantTask", false);
        payload.put("riskDisclosureConfirmed", flagOr(draft.flag(DraftField.RISK_DISCLOSURE_CONFIRMED), false));
        payload.put("sensitiveReason", "HIGH".equalsIgnoreCase(draft.text(DraftField.RISK_LEVEL))
                ? "深夜 / 上门 / 涉及隐私位置" : null);
        return payload;
    }

    String description(TaskDraft draft) {
        List<String> parts = new ArrayList<>();
        String title = draft.text(DraftField.TITLE);
        if (title != null && !title.isBlank()) {
            parts.add(title.trim());
        }
        String location = draft.text(DraftField.LOCATION);
        if (location != null && !location.isBlank()) {
            parts.add("取件地点：" + location.trim());
        }
        String deliveryLocation = draft.text(DraftField.DELIVERY_LOCATION);
        if (deliveryLocation != null && !deliveryLocation.isBlank()) {
            parts.add("送达地点：" + deliveryLocation.trim());
        }
        Integer itemCount = draft.integer(DraftField.ITEM_COUNT);
        if (itemCount != null) {
            parts.add("件数：" + itemCount + " 件");
        }
        String standard = draft.text(DraftField.COMPLETION_STANDARD);
        if (standard != null && !standard.isBlank()) {
            parts.add("完成标准：" + standard.trim());
        }
        String text = parts.isEmpty() ? "校园互助任务" : String.join("\n", parts);
        if (!Boolean.TRUE.equals(draft.flag(DraftField.SHARE_DORM_ROOM))) {
            text = ConstraintEvaluators.redactPreciseRoom(text);
        }
        return text.isBlank() ? "校园互助任务" : text;
    }

    private String resolveBaseUrl() {
        String configured = properties.getCore().getBaseUrl();
        if (configured != null && !configured.isBlank()) {
            String trimmed = configured.trim();
            return trimmed.endsWith("/") ? trimmed.substring(0, trimmed.length() - 1) : trimmed;
        }
        return "http://127.0.0.1:" + localPort;
    }

    private String extractErrorMessage(RestClientResponseException ex) {
        String body = ex.getResponseBodyAsString();
        if (!body.isBlank()) {
            try {
                JsonNode root = objectMapper.readTree(body);
                String message = root.path("message").asText("");
                List<String> details = new ArrayList<>();
                JsonNode detailsNode = root.path("details");
                if (detailsNode.isArray()) {
                    for (JsonNode detail : detailsNode) {
                        String text = detail.asText("");
                        if (!text.isBlank()) {
                            details.add(text);
                        }
                    }
                }
                if (!details.isEmpty()) {
                    String joined = String.join("; ", details);
                    return message.isBlank() ? joined : message + " (" + joined + ")";
                }
                if (!message.isBlank()) {
                    return message;
                }
            } catch (JsonProcessingException ignored) {
                return "HTTP " + ex.getStatusCode().value() + ": " + ex.getStatusText();
            }
        }
        return "HTTP " + ex.getStatusCode().value() + ": " + ex.getStatusText();
    }

    private static String categoryOf(String value) {
        String normalized = valueOr(value, "ERRAND").toUpperCase(Locale.ROOT);
        return VALID_CATEGORIES.contains(normalized) ? normalized : "ERRAND";
    }

    private static String rewardTypeOf(String value) {
        String normalized = valueOr(value, "NEGOTIABLE").toUpperCase(Locale.ROOT);
        return VALID_REWARD_TYPES.contains(normalized) ? normalized : "NEGOTIABLE";
    }

    private static String valueOr(String value, String fallback) {
        return value == null || value.isBlank() ? fallback : value;
    }

    private static Boolean flagOr(Boolean value, boolean fallback) {
        return value == null ? fallback : value;
    }
}
