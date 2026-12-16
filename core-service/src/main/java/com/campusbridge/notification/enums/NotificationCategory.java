package com.campusbridge.notification.enums;

import com.campusbridge.common.enums.NotificationType;
import java.util.EnumSet;
import java.util.Set;

public enum NotificationCategory {
    TASK, SOCIAL, SYSTEM;

    public static NotificationCategory of(NotificationType type) {
        return switch (type) {
            case POST_REPLY, REPLY_PINNED, USER_FOLLOWED -> SOCIAL;
            case ACCOUNT_DISABLED, ACCOUNT_ENABLED, CONTENT_REVIEWED, REPORT_RESOLVED,
                    VERIFICATION_REVIEWED, WELCOME -> SYSTEM;
            case APPLICATION_ACCEPTED, APPLICATION_CREATED, APPLICATION_REJECTED, COMPLETION_CONFIRMED,
                    COMPLETION_REJECTED, CONFIRMATION_TIMEOUT_COMPLETED, CONFIRMATION_TIMEOUT_REMINDER,
                    DIRECT_ACCEPTED, DISPUTE_OPENED, DISPUTE_RESOLVED,
                    OPEN_TIMEOUT_CANCELLED, TASK_CANCELLED, PROOF_SUBMITTED, APPLICATION_CANCELLED,
                    NEGOTIATION_REQUESTED, NEGOTIATION_ACCEPTED, NEGOTIATION_REJECTED,
                    NEGOTIATION_WITHDRAWN, NEGOTIATION_EXPIRED, DELIVERY_TIMEOUT_CANCELLED,
                    DELIVERY_REMINDER, DELIVERY_OVERDUE, DELIVERY_EXTENDED,
                    REVIEW_RECEIVED -> TASK;
        };
    }

    public Set<NotificationType> types() {
        var types = EnumSet.allOf(NotificationType.class);
        types.removeIf(type -> of(type) != this);
        return types;
    }
}
