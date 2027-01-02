package com.campusbridge.notification.stream;

import java.util.UUID;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

public interface NotificationStreams {
    SseEmitter subscribe(UUID userId, String sid);
}
