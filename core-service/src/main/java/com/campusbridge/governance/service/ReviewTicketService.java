package com.campusbridge.governance.service;

import com.campusbridge.common.page.PagedResult;
import com.campusbridge.common.spi.ContentTarget;
import com.campusbridge.file.dto.view.FileContent;
import com.campusbridge.governance.dto.view.AuthorReviewView;
import com.campusbridge.governance.entity.ReviewTicket;
import com.campusbridge.governance.enums.TicketStatus;

public interface ReviewTicketService {
    ReviewTicket decide(long id, long admin, boolean approve, String reason);

    ReviewTicket get(long id);

    AuthorReviewView latestForAuthor(long authorId, ContentTarget type, long targetId);

    PagedResult<ReviewTicket> list(TicketStatus status, ContentTarget type, int page, int size);

    FileContent image(long ticketId, long fileId);
}
