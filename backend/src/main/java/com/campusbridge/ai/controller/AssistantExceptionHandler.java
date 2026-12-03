package com.campusbridge.ai.controller;

import com.campusbridge.ai.agent.AssistantException;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.LinkedHashMap;
import java.util.Map;

/** Agent 层自己的异常出口：错误码 + 为什么，别让前端只看到 500。 */
@Order(Ordered.HIGHEST_PRECEDENCE)
@RestControllerAdvice(assignableTypes = {AssistantController.class, StreamController.class})
public class AssistantExceptionHandler {

    @ExceptionHandler(AssistantException.class)
    public ResponseEntity<Map<String, Object>> handle(AssistantException ex) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("code", ex.code());
        body.put("message", ex.getMessage());
        body.put("status", ex.status());
        return ResponseEntity.status(HttpStatus.valueOf(ex.status()))
                .contentType(MediaType.APPLICATION_JSON)
                .body(body);
    }
}
