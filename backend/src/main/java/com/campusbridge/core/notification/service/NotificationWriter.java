package com.campusbridge.core.notification.service;

import com.campusbridge.core.common.event.NotificationRequested;

public interface NotificationWriter {
    void write(NotificationRequested request);
}
