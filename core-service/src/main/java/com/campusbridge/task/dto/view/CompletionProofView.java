package com.campusbridge.task.dto.view;

import com.campusbridge.task.entity.CompletionProof;
import java.time.LocalDateTime;

public record CompletionProofView(Long id, Long taskId, Long fulfillmentId, String rejectReason,
        LocalDateTime rejectedAt, Long submitterId, String description, LocalDateTime submittedAt,
        LocalDateTime deliveryDeadline) {
    public static CompletionProofView from(CompletionProof row) {
        return new CompletionProofView(row.getId(), row.getTaskId(), row.getFulfillmentId(),
                row.getRejectReason(), row.getRejectedAt(), row.getSubmitterId(), row.getDescription(),
                row.getSubmittedAt(),
                row.getDeliveryDeadline());
    }
}
