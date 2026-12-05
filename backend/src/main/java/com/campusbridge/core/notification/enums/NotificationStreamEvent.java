package com.campusbridge.core.notification.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum NotificationStreamEvent {
    CONNECTED("connected"),
    CREATED("notification.created"),
    READ("notification.read"),
    READ_ALL("notification.read-all");

    private final String eventName;
}
