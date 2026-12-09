package com.campusbridge.core.task.dto.view;

import com.campusbridge.core.task.entity.TaskFulfillment;
import com.campusbridge.core.task.enums.FulfillmentStatus;
import java.time.LocalDateTime;

public record TaskFulfillmentView(Long id, Long taskId, Long requesterId, Long providerId,
        String requesterName, String providerName, FulfillmentStatus status, String withdrawReason,
        LocalDateTime acceptedAt, LocalDateTime submittedAt,
        LocalDateTime completedAt, LocalDateTime closedAt, LocalDateTime updatedAt) {
    public static TaskFulfillmentView from(TaskFulfillment row) {
        return new TaskFulfillmentView(row.getId(), row.getTaskId(), row.getRequesterId(), row.getProviderId(),
                row.getRequesterName(), row.getProviderName(), row.getStatus(), row.getWithdrawReason(),
                row.getAcceptedAt(), row.getSubmittedAt(),
                row.getCompletedAt(), row.getClosedAt(), row.getUpdatedAt());
    }
}
