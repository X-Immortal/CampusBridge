package com.campusbridge.core.community.enums;

public enum PostStatus {
    PUBLISHED, PENDING_REVIEW, HIDDEN, CLOSED, DELETED, REJECTED;

    public boolean isPubliclyVisible() {
        return this == PUBLISHED || this == CLOSED;
    }

    public boolean isEditableByAuthor() {
        return isPubliclyVisible() || this == REJECTED;
    }
}
