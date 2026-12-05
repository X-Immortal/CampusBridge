package com.campusbridge.core.task.dto.view;

import com.campusbridge.core.task.enums.FulfillmentStatus;
import java.time.LocalDateTime;

public record FulfillmentView(Long id, Long providerId, FulfillmentStatus status, LocalDateTime acceptedAt) {
}
