package com.campusbridge.core.common.spi;

public interface ContentReviewHandler {
    ContentTarget targetType();
    void approve(long targetId, long adminId);
    void reject(long targetId, long adminId, String reason);
}
