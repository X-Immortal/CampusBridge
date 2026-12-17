package com.campusbridge.task.dto.view;

import com.campusbridge.task.entity.TaskNegotiation;
import com.campusbridge.task.enums.NegotiationExpiry;
import com.campusbridge.task.enums.NegotiationStatus;
import java.time.LocalDateTime;

public record NegotiationView(long id, long initiatorId, String reason,
        LocalDateTime createdAt,
        LocalDateTime expiresAt, NegotiationStatus status, Long handlerId, LocalDateTime handledAt,
        String rejectionReason, NegotiationExpiry expiryReason) {
    public static NegotiationView from(TaskNegotiation row, LocalDateTime now) {
        return from(row, now, null);
    }

    public static NegotiationView from(TaskNegotiation row, LocalDateTime now, LocalDateTime cancellationAt) {
        boolean cancelledFirst = cancellationAt != null && cancellationAt.isBefore(row.getExpiresAt());
        var deadline = cancelledFirst ? cancellationAt : row.getExpiresAt();
        boolean expired = row.getStatus() == NegotiationStatus.PENDING && !deadline.isAfter(now);
        var reason = cancelledFirst ? NegotiationExpiry.CANCELLED : NegotiationExpiry.TIMEOUT;
        return new NegotiationView(row.getId(), row.getInitiatorId(), row.getReason(),
                row.getCreatedAt(), row.getExpiresAt(),
                expired ? NegotiationStatus.EXPIRED : row.getStatus(), row.getHandlerId(),
                expired ? deadline : row.getHandledAt(), row.getRejectionReason(),
                expired ? reason : row.getExpiryReason());
    }
}
