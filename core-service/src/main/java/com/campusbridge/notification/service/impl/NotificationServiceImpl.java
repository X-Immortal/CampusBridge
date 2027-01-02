package com.campusbridge.notification.service.impl;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campusbridge.common.error.BusinessException;
import com.campusbridge.common.error.ErrorCode;
import com.campusbridge.common.page.PagedResult;
import com.campusbridge.common.web.ApiPaths;
import com.campusbridge.notification.dto.query.NotificationQuery;
import com.campusbridge.notification.dto.view.NotificationUnreadView;
import com.campusbridge.notification.dto.view.NotificationView;
import com.campusbridge.notification.dto.view.ReadAllNotificationsView;
import com.campusbridge.notification.enums.NotificationCategory;
import com.campusbridge.notification.enums.NotificationStreamEvent;
import com.campusbridge.notification.event.NotificationChanged;
import com.campusbridge.notification.event.ReadAllNotificationsEvent;
import com.campusbridge.notification.mapper.NotificationMapper;
import com.campusbridge.notification.service.NotificationService;
import java.time.LocalDateTime;
import java.util.EnumMap;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional
public class NotificationServiceImpl implements NotificationService {
    private final NotificationMapper notificationMapper;
    private final ApiPaths paths;
    private final ApplicationEventPublisher events;

    @Override
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public PagedResult<NotificationView> list(UUID userId, NotificationQuery query) {
        var result = notificationMapper.listForReceiver(Page.of(query.getPage(), query.getSize()), userId, query);
        return new PagedResult<>(result.getRecords().stream().map(row -> row.toView(paths)).toList(),
                query.getPage(), query.getSize(), result.getTotal());
    }

    @Override
    @Transactional(readOnly = true)
    public NotificationUnreadView countUnread(UUID userId) {
        var counts = new EnumMap<NotificationCategory, Long>(NotificationCategory.class);
        for (var row : notificationMapper.unreadTotals(userId)) {
            counts.merge(NotificationCategory.of(row.type()), row.total(), Long::sum);
        }
        long task = counts.getOrDefault(NotificationCategory.TASK, 0L);
        long social = counts.getOrDefault(NotificationCategory.SOCIAL, 0L);
        long system = counts.getOrDefault(NotificationCategory.SYSTEM, 0L);
        return new NotificationUnreadView(task + social + system, task, social, system);
    }

    @Override
    @Transactional(readOnly = true)
    public NotificationView get(UUID userId, UUID notificationId) {
        var notification = notificationMapper.findForReceiver(userId, notificationId);
        if (notification == null) {
            throw new BusinessException(ErrorCode.NOTIFICATION_NOT_FOUND);
        }
        return notification.toView(paths);
    }

    @Override
    public void delete(UUID userId, UUID notificationId) {
        if (notificationMapper.deleteForReceiver(userId, notificationId) != 1) {
            throw new BusinessException(ErrorCode.NOTIFICATION_NOT_FOUND);
        }
    }

    @Override
    public NotificationView markRead(UUID userId, UUID notificationId) {
        int updated = notificationMapper.markRead(userId, notificationId, LocalDateTime.now());
        NotificationView view = get(userId, notificationId);
        if (updated == 1) {
            events.publishEvent(new NotificationChanged(userId, NotificationStreamEvent.READ, view));
        }
        return view;
    }

    @Override
    public ReadAllNotificationsView markAllRead(UUID userId) {
        var ids = notificationMapper.lockUnreadIds(userId);
        if (ids.isEmpty()) {
            return new ReadAllNotificationsView(0, ids);
        }
        int updated = notificationMapper.markBatchRead(userId, ids, LocalDateTime.now());
        if (updated != ids.size()) {
            throw new BusinessException(ErrorCode.RESOURCE_CONFLICT);
        }
        events.publishEvent(new NotificationChanged(userId, NotificationStreamEvent.READ_ALL,
                new ReadAllNotificationsEvent(updated)));
        return new ReadAllNotificationsView(updated, ids);
    }
}
