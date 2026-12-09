package com.campusbridge.common.event;

import com.campusbridge.common.spi.ContentTarget;

public record ContentReviewWithdrawn(ContentTarget targetType, long targetId, long authorId) {
}
