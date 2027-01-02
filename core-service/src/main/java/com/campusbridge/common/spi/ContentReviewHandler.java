package com.campusbridge.common.spi;

import java.util.UUID;

public interface ContentReviewHandler {
    ContentTarget targetType();

    void lockForDecision(UUID targetId, java.util.Map<String, Object> snapshot);

    void approve(UUID targetId, UUID adminId);
    void reject(UUID targetId, UUID adminId, String reason);
}
