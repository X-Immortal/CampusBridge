package com.campusbridge.task.enums;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "单次履约状态")
public enum FulfillmentStatus {
    IN_PROGRESS, PENDING_CONFIRMATION, DISPUTED, COMPLETED, WITHDRAWN, TERMINATED;

    public boolean isCompleted() {
        return this == COMPLETED;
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
