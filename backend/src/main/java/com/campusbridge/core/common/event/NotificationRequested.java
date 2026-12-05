package com.campusbridge.core.common.event;

import com.campusbridge.core.common.enums.NotificationType;
import com.campusbridge.core.common.spi.RelatedType;

public record NotificationRequested(long receiverId, NotificationType type, String title, String content,
                                    RelatedType relatedType, Long relatedId) {
}
