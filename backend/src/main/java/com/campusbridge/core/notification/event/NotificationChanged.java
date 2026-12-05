package com.campusbridge.core.notification.event;

public record NotificationChanged(long receiverId, String event, Object payload) {
}
