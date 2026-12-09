package com.campusbridge.core.notification.service;

import com.campusbridge.core.common.PagedResult;
import com.campusbridge.core.notification.dto.query.NotificationQuery;
import com.campusbridge.core.notification.dto.view.NotificationView;
import com.campusbridge.core.notification.dto.view.ReadAllNotificationsView;

public interface NotificationService {

    PagedResult<NotificationView> list(Long userId, NotificationQuery query);
    long countUnread(Long userId);
    NotificationView get(Long userId, Long notificationId);
    void delete(Long userId, Long notificationId);
    NotificationView markRead(Long userId, Long notificationId);
    ReadAllNotificationsView markAllRead(Long userId);
}
