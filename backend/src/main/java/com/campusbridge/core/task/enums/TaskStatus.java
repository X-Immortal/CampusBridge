package com.campusbridge.core.task.enums;

public enum TaskStatus {
    DRAFT, PENDING_REVIEW, OPEN, IN_PROGRESS, COMPLETED, CANCELLED, TERMINATED, REJECTED;

    public boolean isCancellable() {
        return this == OPEN || this == PENDING_REVIEW;
    }

    public boolean isRepostable() {
        return this == CANCELLED || this == COMPLETED || this == TERMINATED;
    }

    public boolean isReportable() {
        return this != DRAFT && this != REJECTED;
    }
}
