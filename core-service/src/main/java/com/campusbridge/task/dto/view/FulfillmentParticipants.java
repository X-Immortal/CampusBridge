package com.campusbridge.task.dto.view;

import com.campusbridge.task.enums.FulfillmentStatus;

public record FulfillmentParticipants(long id, long requesterId, long providerId, FulfillmentStatus status) {
}
