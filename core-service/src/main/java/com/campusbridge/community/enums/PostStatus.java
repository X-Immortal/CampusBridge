package com.campusbridge.community.enums;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "帖子可见性与状态")
public enum PostStatus {
    PUBLISHED, PENDING_REVIEW, HIDDEN,
    /** 仅用于公开帖子的展示与筛选，评论开关独立存储。 */
    CLOSED, DELETED, REJECTED;

    public boolean isPubliclyVisible() {
        return this == PUBLISHED || this == CLOSED;
    }

    public boolean isEditableByAuthor() {
        return isPubliclyVisible() || this == REJECTED;
    }
}
