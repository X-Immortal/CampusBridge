package com.campusbridge.task.dto.view;

import com.campusbridge.task.entity.TaskFulfillment;
import com.campusbridge.task.enums.FulfillmentStatus;
import java.time.LocalDateTime;

public record FulfillmentView(Long id, Long providerId, FulfillmentStatus status, LocalDateTime acceptedAt,
        LocalDateTime deliveryDeadline) {
    public static FulfillmentView from(TaskFulfillment row) {
        return new FulfillmentView(row.getId(), row.getProviderId(), row.getStatus(), row.getAcceptedAt(),
                row.getDeliveryDeadline());
    }
}
