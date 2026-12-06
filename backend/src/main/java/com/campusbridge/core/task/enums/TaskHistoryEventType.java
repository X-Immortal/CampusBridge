package com.campusbridge.core.task.enums;

import com.campusbridge.core.common.enums.NotificationType;

public enum TaskHistoryEventType {
    DRAFT_SAVED,
    CREATED,
    UPDATED,
    REPOSTED_FROM,
    SUBMITTED_FOR_REVIEW,
    MODERATION_APPROVED,
    MODERATION_REJECTED,
    WITHDRAWN_FROM_REVIEW,
    DIRECT_ACCEPTED,
    APPLICATION_ACCEPTED,
    PROOF_SUBMITTED,
    COMPLETION_REJECTED,
    COMPLETION_CONFIRMED,
    PROVIDER_WITHDRAWN,
    TASK_CANCELLED,
    DISPUTE_OPENED,
    DISPUTE_EVIDENCE_ADDED,
    DISPUTE_RESOLVED,
    REPORT_TAKEDOWN,
    OPEN_TIMEOUT_REMINDER,
    OPEN_TIMEOUT_CANCELLED,
    CONFIRMATION_TIMEOUT_REMINDER,
    CONFIRMATION_TIMEOUT_COMPLETED;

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
            case OPEN_TIMEOUT_REMINDER -> NotificationType.OPEN_TIMEOUT_REMINDER;
            case OPEN_TIMEOUT_CANCELLED -> NotificationType.OPEN_TIMEOUT_CANCELLED;
            case CONFIRMATION_TIMEOUT_REMINDER -> NotificationType.CONFIRMATION_TIMEOUT_REMINDER;
            case CONFIRMATION_TIMEOUT_COMPLETED -> NotificationType.CONFIRMATION_TIMEOUT_COMPLETED;
            default -> throw new IllegalStateException("该任务历史事件不发送通知：" + this);
        };
    }
}
