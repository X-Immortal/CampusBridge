package com.campusbridge.core.notification.event;

import com.campusbridge.core.notification.enums.NotificationStreamEvent;

public record NotificationChanged(long receiverId, NotificationStreamEvent event, Object payload) {
}
