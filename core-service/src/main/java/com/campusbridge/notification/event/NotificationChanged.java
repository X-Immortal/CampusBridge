package com.campusbridge.notification.event;

import com.campusbridge.notification.enums.NotificationStreamEvent;
import java.util.UUID;

public record NotificationChanged(UUID receiverId, NotificationStreamEvent event, Object payload) {
}
