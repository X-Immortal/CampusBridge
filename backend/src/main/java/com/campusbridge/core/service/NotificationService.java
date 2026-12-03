package com.campusbridge.core.service;

import com.campusbridge.core.common.PagedResult;
import com.campusbridge.core.dto.query.NotificationQuery;
import com.campusbridge.core.dto.view.NotificationView;
import com.campusbridge.core.dto.view.ReadAllNotificationsView;
import com.campusbridge.core.enums.NotificationType;

public interface NotificationService {
    void create(Long receiverId, NotificationType type, String title, String content,
                Long relatedId);
    PagedResult<NotificationView> list(Long userId, NotificationQuery query);
    long countUnread(Long userId);
    NotificationView markRead(Long userId, Long notificationId);
    ReadAllNotificationsView markAllRead(Long userId);
}
