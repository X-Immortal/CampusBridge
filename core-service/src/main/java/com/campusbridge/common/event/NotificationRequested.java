package com.campusbridge.common.event;

import com.campusbridge.common.enums.NotificationType;
import com.campusbridge.common.spi.RelatedType;

public record NotificationRequested(long receiverId, NotificationType type, String title, String content,
                                    RelatedType relatedType, Long relatedId, Long actorId, Long replyId,
                                    Long negotiationId, Long applicationId, Long proofId) {
    public NotificationRequested(long receiverId, NotificationType type, String title, String content,
                                 RelatedType relatedType, Long relatedId, Long actorId, Long replyId) {
        this(receiverId, type, title, content, relatedType, relatedId, actorId, replyId, null, null, null);
    }

    public NotificationRequested(long receiverId, NotificationType type, String title, String content,
                                 RelatedType relatedType, Long relatedId) {
        this(receiverId, type, title, content, relatedType, relatedId, null, null);
    }
}
