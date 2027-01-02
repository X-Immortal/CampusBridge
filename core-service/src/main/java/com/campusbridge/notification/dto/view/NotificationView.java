package com.campusbridge.notification.dto.view;

import com.campusbridge.common.enums.NotificationType;
import com.campusbridge.common.spi.RelatedType;
import com.campusbridge.notification.entity.Notification;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDateTime;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

@Schema(description = "站内通知")
public record NotificationView(UUID id, NotificationType type, String title, String content, RelatedType relatedType,
                               @Nullable UUID relatedId, @Nullable LocalDateTime readAt, LocalDateTime createdAt,
                               @Nullable NotificationActor actor, @Nullable String subjectTitle,
                               @Nullable NotificationReply reply, boolean targetUnavailable,
                               @Nullable UUID negotiationId, @Nullable UUID applicationId, @Nullable UUID proofId) {

    public record NotificationActor(UUID id, String nickname, @Nullable String avatarUrl, boolean following,
                                    boolean followsYou, boolean canFollow) {
    }

    public record NotificationReply(UUID id, UUID rootId, String content, @Nullable UUID parentId,
                                    @Nullable String parentContent, @Nullable String thumbnailUrl, boolean canReply) {
    }

    public static NotificationView from(Notification notification) {
        return new NotificationView(notification.getId(), notification.getType(), notification.getTitle(),
                notification.getContent(), notification.getRelatedType(), notification.getRelatedId(),
                notification.getReadAt(), notification.getCreatedAt(), null, null, null, false,
                notification.getNegotiationId(), notification.getApplicationId(), notification.getProofId());
    }
}
