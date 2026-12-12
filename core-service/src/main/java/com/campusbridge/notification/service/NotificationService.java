package com.campusbridge.notification.service;

import com.campusbridge.common.page.PagedResult;
import com.campusbridge.notification.dto.view.NotificationUnreadView;
import com.campusbridge.notification.dto.query.NotificationQuery;
import com.campusbridge.notification.dto.view.NotificationView;
import com.campusbridge.notification.dto.view.ReadAllNotificationsView;

public interface NotificationService {

    PagedResult<NotificationView> list(Long userId, NotificationQuery query);
    NotificationUnreadView countUnread(Long userId);
    NotificationView get(Long userId, Long notificationId);
    void delete(Long userId, Long notificationId);
    NotificationView markRead(Long userId, Long notificationId);
    ReadAllNotificationsView markAllRead(Long userId);
}
