package com.campusbridge.core.notification.dto.view;

import com.campusbridge.core.common.enums.NotificationType;
import com.campusbridge.core.notification.entity.Notification;
import com.campusbridge.core.common.spi.RelatedType;
import java.time.LocalDateTime;

public record NotificationView(Long id, NotificationType type, String title, String content,
                               RelatedType relatedType, Long relatedId,
                               LocalDateTime readAt, LocalDateTime createdAt) {
    public static NotificationView from(Notification notification) {
        return new NotificationView(notification.getId(), notification.getType(), notification.getTitle(),
                notification.getContent(), notification.getRelatedType(), notification.getRelatedId(),
                notification.getReadAt(), notification.getCreatedAt());
    }
}
