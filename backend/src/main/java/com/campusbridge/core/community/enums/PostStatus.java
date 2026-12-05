package com.campusbridge.core.community.enums;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "帖子可见性与状态")
public enum PostStatus {
    PUBLISHED, PENDING_REVIEW, HIDDEN, CLOSED, DELETED, REJECTED;

    public boolean isPubliclyVisible() {
        return this == PUBLISHED || this == CLOSED;
    }

    public boolean isEditableByAuthor() {
        return isPubliclyVisible() || this == REJECTED;
    }
}
