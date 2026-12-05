package com.campusbridge.core.common.event;

import com.campusbridge.core.common.spi.ContentTarget;

public record ContentReviewWithdrawn(ContentTarget targetType, long targetId, long authorId) {
}
