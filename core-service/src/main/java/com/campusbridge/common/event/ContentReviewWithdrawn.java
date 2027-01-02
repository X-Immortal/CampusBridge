package com.campusbridge.common.event;

import com.campusbridge.common.spi.ContentTarget;
import java.util.UUID;

public record ContentReviewWithdrawn(ContentTarget targetType, UUID targetId, UUID authorId) {
}
