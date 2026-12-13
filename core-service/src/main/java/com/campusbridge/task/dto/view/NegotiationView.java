package com.campusbridge.task.dto.view;

import com.campusbridge.task.entity.FulfillmentNegotiation;
import com.campusbridge.task.enums.NegotiationExpiry;
import com.campusbridge.task.enums.NegotiationKind;
import com.campusbridge.task.enums.NegotiationStatus;
import java.time.LocalDateTime;

public record NegotiationView(long id, NegotiationKind kind, long initiatorId, String reason,
        LocalDateTime originalDeadline, LocalDateTime proposedDeadline, LocalDateTime createdAt,
        LocalDateTime expiresAt, NegotiationStatus status, Long handlerId, LocalDateTime handledAt,
        String rejectionReason, NegotiationExpiry expiryReason) {
    public static NegotiationView from(FulfillmentNegotiation row, LocalDateTime now) {
        boolean expired = row.expiredAt(now);
        return new NegotiationView(row.getId(), row.getKind(), row.getInitiatorId(), row.getReason(),
                row.getOriginalDeadline(), row.getProposedDeadline(), row.getCreatedAt(), row.getExpiresAt(),
                expired ? NegotiationStatus.EXPIRED : row.getStatus(), row.getHandlerId(),
                expired ? row.getExpiresAt() : row.getHandledAt(), row.getRejectionReason(),
                expired ? NegotiationExpiry.TIMEOUT : row.getExpiryReason());
    }
}
