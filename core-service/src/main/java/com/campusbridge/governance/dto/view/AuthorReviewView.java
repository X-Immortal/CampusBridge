package com.campusbridge.governance.dto.view;

import com.campusbridge.governance.enums.TicketStatus;
import java.time.LocalDateTime;
import org.jspecify.annotations.Nullable;

public record AuthorReviewView(TicketStatus status, @Nullable String decisionNote, @Nullable LocalDateTime handledAt) {
}
