package com.campusbridge.config;

import com.campusbridge.account.security.UserPrincipal;
import com.campusbridge.common.web.ApiPaths;
import com.campusbridge.common.error.ErrorCode;
import com.campusbridge.common.web.ErrorResponse;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.swagger.v3.core.converter.ModelConverters;
import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.Operation;
import io.swagger.v3.oas.models.headers.Header;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.media.Content;
import io.swagger.v3.oas.models.media.IntegerSchema;
import io.swagger.v3.oas.models.media.MediaType;
import io.swagger.v3.oas.models.media.Schema;
import io.swagger.v3.oas.models.responses.ApiResponse;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import io.swagger.v3.oas.models.servers.Server;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.Set;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springdoc.core.customizers.OperationCustomizer;
import org.springdoc.core.providers.ObjectMapperProvider;
import org.springdoc.core.utils.SpringDocUtils;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.RequestPart;

import static org.springframework.http.MediaType.ALL_VALUE;
import static org.springframework.http.MediaType.APPLICATION_JSON_VALUE;

@Configuration(proxyBeanMethods = false)
public class OpenApiConfig {
    private static final Set<String> PUBLIC_READS = Set.of(
            "/tasks", "/tasks/{taskId}", "/posts", "/posts/{postId}",
            "/posts/tags/recommended", "/posts/{postId}/replies",
            "/posts/{postId}/replies/{replyId}/location",
            "/posts/{postId}/images/{fileId}", "/posts/{postId}/replies/{rootReplyId}/children",
            "/users/{userId}/profile", "/users/{userId}/avatar", "/users/{userId}/tasks",
            "/users/{userId}/posts", "/users/{userId}/following", "/users/{userId}/followers",
            "/users/{userId}/reviews", "/users/{userId}/review-summary",
            "/home/recommendations", "/content");
    private static final Set<String> CSRF_WRITES = Set.of(
            "/auth/login", "/auth/refresh", "/auth/logout");

    @Bean
    OpenAPI campusBridgeOpenApi(ApiPaths apiPaths) {
        SpringDocUtils.getConfig().addRequestWrapperToIgnore(UserPrincipal.class, CsrfToken.class)
                .addAnnotationsToIgnore(AuthenticationPrincipal.class);
        var components = new Components().addSecuritySchemes("bearerAuth", new SecurityScheme()
                .type(SecurityScheme.Type.HTTP).scheme("bearer").bearerFormat("JWT"))
                .addSecuritySchemes("csrfHeader", apiKey(SecurityScheme.In.HEADER, "X-XSRF-TOKEN"))
                .addSecuritySchemes("csrfCookie", apiKey(SecurityScheme.In.COOKIE, "XSRF-TOKEN"))
                .addSecuritySchemes("refreshCookie", apiKey(SecurityScheme.In.COOKIE, "CB-REFRESH"));
        return new OpenAPI()
                .info(new Info().title("CampusBridge HTTP API").version("1.0")
                        .description("由 Controller 与 DTO 生成。业务规则见 docs/core/srs.md。"))
                .servers(List.of(new Server().url(apiPaths.serverUrl())))
                .components(components);
    }

    @Bean
    @ConditionalOnProperty(name = "springdoc.api-docs.enabled", matchIfMissing = true)
    JsonResponseModelConverter jsonResponseModelConverter(ObjectMapperProvider provider, ObjectMapper json) {
        return new JsonResponseModelConverter(provider, json);
    }

    @Bean
    OperationCustomizer multipartArrayBounds() {
        return (operation, handler) -> {
            var body = operation.getRequestBody();
            if (body == null || body.getContent() == null) {
                return operation;
            }
            var multipart = body.getContent().get("multipart/form-data");
            if (multipart == null || multipart.getSchema() == null
                    || multipart.getSchema().getProperties() == null) {
                return operation;
            }
            for (var parameter : handler.getMethodParameters()) {
                var part = parameter.getParameterAnnotation(RequestPart.class);
                var size = parameter.getParameterAnnotation(Size.class);
                if (part == null || size == null) {
                    continue;
                }
                var name = part.name().isEmpty() ? parameter.getParameter().getName() : part.name();
                Schema<?> field = (Schema<?>) multipart.getSchema().getProperties().get(name);
                if (field != null && field.getItems() != null) {
                    field.setMaxItems(size.max());
                    if (size.min() > 0) {
                        field.setMinItems(size.min());
                    }
                }
            }
            return operation;
        };
    }

    @Bean
    OpenApiCustomizer securityAndErrors() {
        return api -> {
            ModelConverters.getInstance(true).readAll(ErrorResponse.class).forEach(api.getComponents()::addSchemas);
            api.getComponents().getSchemas().remove("SseEmitter");
            api.getPaths().forEach((path, item) -> item.readOperationsMap().forEach((verb, operation) ->
                    applySharedContract(path, verb.name(), operation)));
        };
    }

    private static void applySharedContract(String path, String verb, Operation operation) {
        var responses = operation.getResponses();
        boolean publicRead = verb.equals("GET") && PUBLIC_READS.contains(path);
        if (!publicRead && !path.startsWith("/auth/")) {
            operation.addSecurityItem(new SecurityRequirement().addList("bearerAuth"));
            responses.putIfAbsent("401", new ApiResponse().description("未认证或访问令牌无效"));
        }
        if (CSRF_WRITES.contains(path)) {
            var cookies = new SecurityRequirement().addList("csrfCookie").addList("csrfHeader");
            if (path.endsWith("/refresh")) {
                cookies.addList("refreshCookie");
            }
            operation.addSecurityItem(cookies);
            responses.putIfAbsent("403", new ApiResponse().description("CSRF 验证失败"));
        }
        if (path.startsWith("/admin/")) {
            String requirement = "需要当前账号具有 ADMIN 角色。";
            operation.setDescription(operation.getDescription() == null
                    ? requirement : operation.getDescription() + "\n\n" + requirement);
            responses.putIfAbsent("403", new ApiResponse().description("账号无管理权限"));
        }

        var request = operation.getRequestBody();
        if (request != null && request.getContent() != null
                && request.getContent().containsKey(org.springframework.http.MediaType.MULTIPART_FORM_DATA_VALUE)) {
            responses.putIfAbsent("413", new ApiResponse()
                    .description(ErrorCode.REQUEST_TOO_LARGE.getDefaultMessage()));
        }

        responses.forEach((status, response) -> {
            if (status.matches("[45]\\d{2}")) {
                documentError(Integer.parseInt(status), response);
            } else if (status.matches("2\\d{2}") && !status.equals("204")) {
                documentJsonSuccess(response);
            }
        });
        var noContent = responses.get("204");
        if (noContent != null) {
            noContent.setContent(null);
        }
    }

    private static void documentJsonSuccess(ApiResponse response) {
        var content = response.getContent();
        var wildcard = content == null ? null : content.get(ALL_VALUE);
        if (wildcard != null && wildcard.getSchema() != null
                && !"binary".equals(wildcard.getSchema().getFormat())) {
            content.remove(ALL_VALUE);
            content.putIfAbsent(APPLICATION_JSON_VALUE, wildcard);
        }
    }

    private static SecurityScheme apiKey(SecurityScheme.In in, String name) {
        return new SecurityScheme().type(SecurityScheme.Type.APIKEY).in(in).name(name);
    }

    private static void documentError(int status, ApiResponse response) {
        String description = response.getDescription();
        if (description == null || description.isBlank() || description.equals(HttpStatus.valueOf(status)
                .getReasonPhrase())) {
            var code = switch (status) {
                case 422 -> ErrorCode.CONTENT_BLOCKED;
                case 502 -> ErrorCode.EMAIL_SEND_FAILED;
                case 503 -> ErrorCode.AUTH_SERVICE_UNAVAILABLE;
                default -> ErrorCode.fromHttpStatus(HttpStatusCode.valueOf(status));
            };
            response.setDescription(code.getDefaultMessage());
        }
        response.setContent(new Content().addMediaType("application/json", new MediaType()
                .schema(new Schema<>().$ref("#/components/schemas/ErrorResponse"))));
        if (status == 429) {
            response.addHeaderObject("Retry-After", new Header().description("等待秒数").schema(new IntegerSchema()));
        }
    }
}
