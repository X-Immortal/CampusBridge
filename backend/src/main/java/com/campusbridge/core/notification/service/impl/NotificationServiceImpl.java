package com.campusbridge.core.notification.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campusbridge.core.common.BusinessException;
import com.campusbridge.core.common.ErrorCode;
import com.campusbridge.core.common.PagedResult;
import com.campusbridge.core.notification.dto.query.NotificationQuery;
import com.campusbridge.core.notification.dto.view.NotificationView;
import com.campusbridge.core.notification.dto.view.ReadAllNotificationsView;
import com.campusbridge.core.notification.entity.Notification;
import com.campusbridge.core.notification.enums.NotificationType;
import com.campusbridge.core.notification.mapper.NotificationMapper;
import com.campusbridge.core.notification.service.NotificationService;
import com.campusbridge.core.common.event.NotificationRequested;
import com.campusbridge.core.common.spi.RelatedType;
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
    public void create(Long receiverId, NotificationType type, String title, String content,
                       Long relatedId) {
        events.publishEvent(new NotificationRequested(receiverId, type.name(), title, content,
                RelatedType.valueOf(type.getRelatedType().name()), relatedId));
    }

    @Override
    public PagedResult<NotificationView> list(Long userId, NotificationQuery query) {
        var filters = Wrappers.<Notification>lambdaQuery().eq(Notification::getReceiverId, userId)
                .isNull(query.isUnreadOnly(), Notification::getReadAt)
                .in(query.getTypes() != null && !query.getTypes().isEmpty(), Notification::getType, query.getTypes());
        if (query.getKeyword() != null && !query.getKeyword().isBlank()) {
            String keyword = query.getKeyword().trim();
            filters.and(group -> group.like(Notification::getTitle, keyword)
                    .or().like(Notification::getContent, keyword));
        }
        Page<Notification> result = notificationMapper.selectPage(new Page<>(query.getPage(), query.getSize()),
                filters.orderByDesc(Notification::getCreatedAt, Notification::getId));
        return new PagedResult<>(result.getRecords().stream().map(NotificationView::from).toList(),
                query.getPage(), query.getSize(), result.getTotal());
    }

    @Override
    public long countUnread(Long userId) {
        return notificationMapper.selectCount(Wrappers.<Notification>lambdaQuery()
                .eq(Notification::getReceiverId, userId).isNull(Notification::getReadAt));
    }

    @Override
    public NotificationView markRead(Long userId, Long notificationId) {
        int updated = notificationMapper.update(null, Wrappers.<Notification>lambdaUpdate()
                .eq(Notification::getId, notificationId).eq(Notification::getReceiverId, userId)
                .isNull(Notification::getReadAt).set(Notification::getReadAt, LocalDateTime.now()));
        Notification notification = notificationMapper.selectOne(Wrappers.<Notification>lambdaQuery()
                .eq(Notification::getId, notificationId).eq(Notification::getReceiverId, userId));
        if (notification == null) {
            throw new BusinessException(ErrorCode.NOTICE_001_NOT_FOUND);
        }
        NotificationView view = NotificationView.from(notification);
        if (updated == 1) {
            events.publishEvent(new NotificationChanged(userId, "notification.read", view));
        }
        return view;
    }

    @Override
    public ReadAllNotificationsView markAllRead(Long userId) {
        int updated = notificationMapper.update(null, Wrappers.<Notification>lambdaUpdate()
                .eq(Notification::getReceiverId, userId).isNull(Notification::getReadAt)
                .set(Notification::getReadAt, LocalDateTime.now()));
        ReadAllNotificationsView result = new ReadAllNotificationsView(updated);
        if (updated > 0) {
            events.publishEvent(new NotificationChanged(userId, "notification.read-all", result));
        }
        return result;
    }
}
