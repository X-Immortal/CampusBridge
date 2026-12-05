package com.campusbridge.core.task.enums;

public enum FulfillmentStatus {
    IN_PROGRESS, PENDING_CONFIRMATION, DISPUTED, COMPLETED, DISPUTE_COMPLETED,
    WITHDRAWN, TERMINATED_PROVIDER_BREACH, TERMINATED_REQUESTER_BREACH;

    public boolean isCompleted() {
        return this == COMPLETED || this == DISPUTE_COMPLETED;
    }

    public boolean isReviewable() {
        return isCompleted();
    }

    public boolean isDisputable() {
        return this == IN_PROGRESS || this == PENDING_CONFIRMATION;
    }

    public boolean isActive() {
        return isDisputable() || this == DISPUTED;
    }
}
