package com.campusbridge.core.governance.service;

import com.campusbridge.core.common.PagedResult;
import com.campusbridge.core.common.spi.ContentTarget;
import com.campusbridge.core.file.dto.view.FileContent;
import com.campusbridge.core.governance.entity.ReviewTicket;
import com.campusbridge.core.governance.enums.TicketStatus;

public interface ReviewTicketService {
    ReviewTicket decide(long id, long admin, boolean approve, String reason);

    ReviewTicket get(long id);

    PagedResult<ReviewTicket> list(TicketStatus status, ContentTarget type, int page, int size);

    FileContent image(long ticketId, long fileId);
}
