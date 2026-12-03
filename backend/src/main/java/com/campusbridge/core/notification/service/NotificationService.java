package com.campusbridge.core.notification.service;

import com.campusbridge.core.common.PagedResult;
import com.campusbridge.core.notification.dto.query.NotificationQuery;
import com.campusbridge.core.notification.dto.view.NotificationView;
import com.campusbridge.core.notification.dto.view.ReadAllNotificationsView;
import com.campusbridge.core.notification.enums.NotificationType;

public interface NotificationService {
    void create(Long receiverId, NotificationType type, String title, String content,
                Long relatedId);
    PagedResult<NotificationView> list(Long userId, NotificationQuery query);
    long countUnread(Long userId);
    NotificationView markRead(Long userId, Long notificationId);
    ReadAllNotificationsView markAllRead(Long userId);
}
