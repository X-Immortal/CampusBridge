package com.campusbridge.common.event;

import com.campusbridge.common.enums.NotificationType;
import com.campusbridge.common.spi.RelatedType;
import java.util.UUID;

public record NotificationRequested(UUID receiverId, NotificationType type, String title, String content,
                                    RelatedType relatedType, UUID relatedId, UUID actorId, UUID replyId,
                                    UUID negotiationId, UUID applicationId, UUID proofId) {
    public NotificationRequested(UUID receiverId, NotificationType type, String title, String content,
                                 RelatedType relatedType, UUID relatedId, UUID actorId, UUID replyId) {
        this(receiverId, type, title, content, relatedType, relatedId, actorId, replyId, null, null, null);
    }

    public NotificationRequested(UUID receiverId, NotificationType type, String title, String content,
                                 RelatedType relatedType, UUID relatedId) {
        this(receiverId, type, title, content, relatedType, relatedId, null, null);
    }
}
