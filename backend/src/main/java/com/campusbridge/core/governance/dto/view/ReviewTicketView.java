package com.campusbridge.core.governance.dto.view;

import com.campusbridge.core.common.spi.ContentTarget;
import com.campusbridge.core.governance.entity.ReviewTicket;
import com.campusbridge.core.governance.enums.TicketStatus;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

public record ReviewTicketView(Long id, ContentTarget targetType, Long targetId, Long authorId,
                               Map<String, String> textSnapshot, List<Long> fileIds, String hitReason,
                               TicketStatus status, Long handlerId, String decisionNote, LocalDateTime createdAt,
                               LocalDateTime handledAt) {
    public static ReviewTicketView from(ReviewTicket row) {
        return new ReviewTicketView(row.getId(), row.getTargetType(), row.getTargetId(), row.getAuthorId(),
                row.getTextSnapshot(), row.getFileIds(), row.getHitReason(), row.getStatus(), row.getHandlerId(),
                row.getDecisionNote(), row.getCreatedAt(), row.getHandledAt());
    }
}
