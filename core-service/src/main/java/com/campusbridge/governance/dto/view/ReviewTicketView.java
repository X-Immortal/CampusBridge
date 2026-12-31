package com.campusbridge.governance.dto.view;

import com.campusbridge.common.spi.ContentTarget;
import com.campusbridge.governance.entity.ReviewTicket;
import com.campusbridge.governance.enums.TicketStatus;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.Nullable;

public record ReviewTicketView(Long id, ContentTarget targetType, Long targetId, Long authorId,
                               Map<String, @Nullable Object> textSnapshot, @Nullable List<Long> fileIds,
                               String hitReason, TicketStatus status, @Nullable Long handlerId,
                               @Nullable String decisionNote, LocalDateTime createdAt,
                               @Nullable LocalDateTime handledAt) {
    public static ReviewTicketView from(ReviewTicket row) {
        return new ReviewTicketView(row.getId(), row.getTargetType(), row.getTargetId(), row.getAuthorId(),
                row.getTextSnapshot(), row.getFileIds(), row.getHitReason(), row.getStatus(), row.getHandlerId(),
                row.getDecisionNote(), row.getCreatedAt(), row.getHandledAt());
    }
}
