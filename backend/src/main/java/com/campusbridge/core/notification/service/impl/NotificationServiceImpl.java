package com.campusbridge.core.notification.service.impl;

import com.campusbridge.core.notification.enums.NotificationStreamEvent;
import com.campusbridge.core.common.BusinessException;
import com.campusbridge.core.common.ErrorCode;
import com.campusbridge.core.common.PagedResult;
import com.campusbridge.core.notification.dto.query.NotificationQuery;
import com.campusbridge.core.notification.dto.view.NotificationView;
import com.campusbridge.core.notification.dto.view.ReadAllNotificationsView;
import com.campusbridge.core.notification.entity.Notification;
import com.campusbridge.core.notification.mapper.NotificationMapper;
import com.campusbridge.core.notification.service.NotificationService;
import com.campusbridge.core.notification.event.NotificationChanged;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
@Transactional
public class NotificationServiceImpl implements NotificationService {
    private final NotificationMapper notificationMapper;

    private final ApplicationEventPublisher events;

    @Override
    public PagedResult<NotificationView> list(Long userId, NotificationQuery query) {
        var result = notificationMapper.listForReceiver(userId, query);
        return new PagedResult<>(result.getRecords().stream().map(NotificationView::from).toList(),
                query.getPage(), query.getSize(), result.getTotal());
    }

    @Override
    public long countUnread(Long userId) {
        return notificationMapper.countUnread(userId);
    }

    @Override
    @Transactional(readOnly = true)
    public NotificationView get(Long userId, Long notificationId) {
        Notification notification = notificationMapper.findForReceiver(userId, notificationId);
        if (notification == null) {
            throw new BusinessException(ErrorCode.NOTIFICATION_NOT_FOUND);
        }
        return NotificationView.from(notification);
    }

    @Override
    public void delete(Long userId, Long notificationId) {
        if (notificationMapper.deleteForReceiver(userId, notificationId) != 1) {
            throw new BusinessException(ErrorCode.NOTIFICATION_NOT_FOUND);
        }
    }

    @Override
    public NotificationView markRead(Long userId, Long notificationId) {
        int updated = notificationMapper.markRead(userId, notificationId, LocalDateTime.now());
        NotificationView view = get(userId, notificationId);
        if (updated == 1) {
            events.publishEvent(new NotificationChanged(userId, NotificationStreamEvent.READ, view));
        }
        return view;
    }

    @Override
    public ReadAllNotificationsView markAllRead(Long userId) {
        int updated = notificationMapper.markAllRead(userId, LocalDateTime.now());
        ReadAllNotificationsView result = new ReadAllNotificationsView(updated);
        if (updated > 0) {
            events.publishEvent(new NotificationChanged(userId, NotificationStreamEvent.READ_ALL, result));
        }
        return result;
    }
}
