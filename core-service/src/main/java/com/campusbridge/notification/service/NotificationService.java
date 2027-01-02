package com.campusbridge.notification.service;

import com.campusbridge.common.page.PagedResult;
import com.campusbridge.notification.dto.view.NotificationUnreadView;
import com.campusbridge.notification.dto.query.NotificationQuery;
import com.campusbridge.notification.dto.view.NotificationView;
import com.campusbridge.notification.dto.view.ReadAllNotificationsView;
import java.util.UUID;

public interface NotificationService {

    PagedResult<NotificationView> list(UUID userId, NotificationQuery query);
    NotificationUnreadView countUnread(UUID userId);
    NotificationView get(UUID userId, UUID notificationId);
    void delete(UUID userId, UUID notificationId);
    NotificationView markRead(UUID userId, UUID notificationId);
    ReadAllNotificationsView markAllRead(UUID userId);
}
