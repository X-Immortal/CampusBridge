package com.campusbridge.notification.dto.view;

import io.swagger.v3.oas.annotations.media.Schema;
import com.campusbridge.common.enums.NotificationType;
import com.campusbridge.notification.entity.Notification;
import com.campusbridge.common.spi.RelatedType;
import java.time.LocalDateTime;

@Schema(description = "站内通知")
public record NotificationView(Long id, NotificationType type, String title, String content,
                               RelatedType relatedType, Long relatedId,
                               @Schema(types = {"string", "null"}, format = "date-time") LocalDateTime readAt,
                               LocalDateTime createdAt, NotificationActor actor, String subjectTitle,
                               NotificationReply reply, boolean targetUnavailable, Long negotiationId) {

    public record NotificationActor(long id, String nickname, String avatarUrl, boolean following,
                                    boolean followsYou, boolean canFollow) {
    }

    public record NotificationReply(long id, long rootId, String content, Long parentId,
                                    String parentContent, String thumbnailUrl, boolean canReply) {
    }

    public static NotificationView from(Notification notification) {
        return new NotificationView(notification.getId(), notification.getType(), notification.getTitle(),
                notification.getContent(), notification.getRelatedType(), notification.getRelatedId(),
                notification.getReadAt(), notification.getCreatedAt(), null, null, null, false,
                notification.getNegotiationId());
    }
}
