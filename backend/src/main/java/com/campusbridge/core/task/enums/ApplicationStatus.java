package com.campusbridge.core.task.enums;

public enum ApplicationStatus {
    PENDING, ACCEPTED, REJECTED, WITHDRAWN, CANCELLED;

    public boolean isResubmittable() {
        return this == WITHDRAWN || this == REJECTED || this == CANCELLED;
    }
}
