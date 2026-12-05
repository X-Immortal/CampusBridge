package com.campusbridge.core.common.event;

import com.campusbridge.core.common.spi.RelatedType;

public record NotificationRequested(long receiverId, String type, String title, String content,
                                    RelatedType relatedType, Long relatedId) {
}
