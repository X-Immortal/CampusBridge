package com.campusbridge.core.task.dto.view;

import com.campusbridge.core.task.enums.FulfillmentStatus;

public record FulfillmentParticipants(long id, long requesterId, long providerId, FulfillmentStatus status) {
}
