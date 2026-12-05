package com.campusbridge.core.task.dto.view;

import com.campusbridge.core.task.entity.CompletionProof;
import java.time.LocalDateTime;

public record CompletionProofView(Long id, Long taskId, Long fulfillmentId, String rejectReason,
        LocalDateTime rejectedAt, Long submitterId, String description, LocalDateTime submittedAt) {
    public static CompletionProofView from(CompletionProof row) {
        return new CompletionProofView(row.getId(), row.getTaskId(), row.getFulfillmentId(),
                row.getRejectReason(), row.getRejectedAt(), row.getSubmitterId(), row.getDescription(),
                row.getSubmittedAt());
    }
}
