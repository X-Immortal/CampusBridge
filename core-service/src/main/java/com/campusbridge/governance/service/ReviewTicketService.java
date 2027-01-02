package com.campusbridge.governance.service;

import com.campusbridge.common.page.PagedResult;
import com.campusbridge.common.spi.ContentTarget;
import com.campusbridge.file.dto.view.FileContent;
import com.campusbridge.governance.dto.view.AuthorReviewView;
import com.campusbridge.governance.entity.ReviewTicket;
import com.campusbridge.governance.enums.TicketStatus;
import java.util.UUID;

public interface ReviewTicketService {
    ReviewTicket decide(UUID id, UUID admin, boolean approve, String reason);

    ReviewTicket get(UUID id);

    AuthorReviewView latestForAuthor(UUID authorId, ContentTarget type, UUID targetId);

    PagedResult<ReviewTicket> list(TicketStatus status, ContentTarget type, int page, int size);

    FileContent image(UUID ticketId, UUID fileId);
}
