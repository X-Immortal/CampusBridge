package com.campusbridge.task.enums;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "任务状态")
public enum TaskStatus {
    PENDING_REVIEW, OPEN, IN_PROGRESS, PENDING_CONFIRMATION, DISPUTED, COMPLETED, CANCELLED, REJECTED;

    public TaskStatus publicStatus() {
        return this == PENDING_CONFIRMATION || this == DISPUTED ? IN_PROGRESS : this;
    }

    public boolean isCancellable() {
        return this == OPEN || this == PENDING_REVIEW;
    }

    public boolean isReportable() {
        return this != REJECTED;
    }
}
