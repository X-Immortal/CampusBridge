package com.campusbridge.task.dto.view;

import com.campusbridge.task.entity.TaskFulfillment;
import com.campusbridge.task.enums.FulfillmentStatus;
import java.time.LocalDateTime;

public record TaskFulfillmentView(Long id, Long taskId, Long requesterId, Long providerId,
        String requesterName, String providerName, FulfillmentStatus status, String withdrawReason,
        LocalDateTime acceptedAt, LocalDateTime submittedAt, LocalDateTime confirmationTimeoutRemindedAt,
        LocalDateTime completedAt, LocalDateTime closedAt, LocalDateTime updatedAt,
        LocalDateTime deliveryDeadline) {
    public static TaskFulfillmentView from(TaskFulfillment row) {
        return new TaskFulfillmentView(row.getId(), row.getTaskId(), row.getRequesterId(), row.getProviderId(),
                row.getRequesterName(), row.getProviderName(), row.getStatus(), row.getWithdrawReason(),
                row.getAcceptedAt(), row.getSubmittedAt(), row.getConfirmationTimeoutRemindedAt(),
                row.getCompletedAt(), row.getClosedAt(), row.getUpdatedAt(),
                row.getDeliveryDeadline());
    }
}
