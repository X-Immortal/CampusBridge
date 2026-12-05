package com.campusbridge.core.notification.stream;

import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

public interface NotificationStreams {
    SseEmitter subscribe(long userId, String sid);
}
