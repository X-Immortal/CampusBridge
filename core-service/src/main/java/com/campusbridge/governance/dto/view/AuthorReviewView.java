package com.campusbridge.governance.dto.view;

import com.campusbridge.governance.enums.TicketStatus;
import java.time.LocalDateTime;

public record AuthorReviewView(TicketStatus status, String decisionNote, LocalDateTime handledAt) {
}
