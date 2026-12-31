package com.campusbridge.task.dto.view;

import com.campusbridge.task.entity.CompletionProof;
import java.time.LocalDateTime;
import org.jspecify.annotations.Nullable;

public record CompletionProofView(Long id, Long taskId, @Nullable String rejectReason,
        @Nullable LocalDateTime rejectedAt, Long submitterId, String description, LocalDateTime submittedAt,
        LocalDateTime deliveryDeadline) {
    public static CompletionProofView from(CompletionProof row) {
        return new CompletionProofView(row.getId(), row.getTaskId(),
                row.getRejectReason(), row.getRejectedAt(), row.getSubmitterId(), row.getDescription(),
                row.getSubmittedAt(),
                row.getDeliveryDeadline());
    }
}
