package com.campusbridge.notification.event;

import org.jspecify.annotations.NullMarked;

@NullMarked
public record ReadAllNotificationsEvent(int updatedCount) {
}
