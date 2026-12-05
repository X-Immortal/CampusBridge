package com.campusbridge.core.review.dto.view;

import com.campusbridge.core.task.enums.FulfillmentStatus;

public record ReviewFulfillment(long id, long requesterId, long providerId, FulfillmentStatus status) {
}
