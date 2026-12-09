package com.campusbridge.notification.event;

import com.campusbridge.notification.enums.NotificationStreamEvent;

public record NotificationChanged(long receiverId, NotificationStreamEvent event, Object payload) {
}
