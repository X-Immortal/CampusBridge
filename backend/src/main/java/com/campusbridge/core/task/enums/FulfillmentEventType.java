package com.campusbridge.core.task.enums;

import com.campusbridge.core.common.enums.NotificationType;

public enum FulfillmentEventType {
    DIRECT_ACCEPTED,
    APPLICATION_ACCEPTED,
    PROOF_SUBMITTED,
    COMPLETION_REJECTED,
    COMPLETION_CONFIRMED,
    CONFIRMATION_TIMEOUT_COMPLETED,
    PROVIDER_WITHDRAWN,
    DISPUTE_OPENED,
    DISPUTE_EVIDENCE_ADDED,
    DISPUTE_RESOLVED;

    public NotificationType notificationType() {
        return switch (this) {
            case DIRECT_ACCEPTED -> NotificationType.DIRECT_ACCEPTED;
            case APPLICATION_ACCEPTED -> NotificationType.APPLICATION_ACCEPTED;
            case PROOF_SUBMITTED -> NotificationType.PROOF_SUBMITTED;
            case COMPLETION_REJECTED -> NotificationType.COMPLETION_REJECTED;
            case COMPLETION_CONFIRMED -> NotificationType.COMPLETION_CONFIRMED;
            case PROVIDER_WITHDRAWN -> NotificationType.PROVIDER_WITHDRAWN;
            case DISPUTE_OPENED -> NotificationType.DISPUTE_OPENED;
            case DISPUTE_RESOLVED -> NotificationType.DISPUTE_RESOLVED;
            case CONFIRMATION_TIMEOUT_COMPLETED -> NotificationType.CONFIRMATION_TIMEOUT_COMPLETED;
            case DISPUTE_EVIDENCE_ADDED -> throw new IllegalStateException("该履约事件不发送通知：" + this);
        };
    }
}
