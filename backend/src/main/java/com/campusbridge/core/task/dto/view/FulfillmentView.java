package com.campusbridge.core.task.dto.view;

import com.campusbridge.core.task.entity.TaskFulfillment;
import com.campusbridge.core.task.enums.FulfillmentStatus;
import java.time.LocalDateTime;

public record FulfillmentView(Long id, Long providerId, FulfillmentStatus status, LocalDateTime acceptedAt) {
    public static FulfillmentView from(TaskFulfillment row) {
        return new FulfillmentView(row.getId(), row.getProviderId(), row.getStatus(), row.getAcceptedAt());
    }
}
