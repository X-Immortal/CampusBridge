package com.campusbridge.common.spi;

public interface ContentReviewHandler {
    ContentTarget targetType();
    default void lockForDecision(long targetId, java.util.Map<String, Object> snapshot) {
    }

    void approve(long targetId, long adminId);
    void reject(long targetId, long adminId, String reason);
}
