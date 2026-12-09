package com.campusbridge.notification.service;

import com.campusbridge.common.event.NotificationRequested;

public interface NotificationWriter {
    void write(NotificationRequested request);
}
