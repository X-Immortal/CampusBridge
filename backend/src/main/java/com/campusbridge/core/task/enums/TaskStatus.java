package com.campusbridge.core.task.enums;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "任务发布与招募状态")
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
