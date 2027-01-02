package com.campusbridge.task.dto.view;

import com.campusbridge.task.entity.TaskNegotiation;
import com.campusbridge.task.enums.NegotiationExpiry;
import com.campusbridge.task.enums.NegotiationStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDateTime;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

public record NegotiationView(UUID id, UUID initiatorId, String reason,
        LocalDateTime createdAt,
        LocalDateTime expiresAt, NegotiationStatus status, @Nullable UUID handlerId, @Nullable LocalDateTime handledAt,
        @Nullable String rejectionReason, @Schema(enumAsRef = true) @Nullable NegotiationExpiry expiryReason) {
    public static NegotiationView from(TaskNegotiation row, LocalDateTime now) {
        return from(row, now, null);
    }

    public static NegotiationView from(TaskNegotiation row, LocalDateTime now,
                                       @Nullable LocalDateTime cancellationAt) {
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
