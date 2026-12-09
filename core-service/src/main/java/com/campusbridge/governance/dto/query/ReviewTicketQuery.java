package com.campusbridge.governance.dto.query;

import com.campusbridge.common.page.PageQuery;
import com.campusbridge.common.spi.ContentTarget;
import com.campusbridge.governance.enums.TicketStatus;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ReviewTicketQuery extends PageQuery {
    private TicketStatus status;
    private ContentTarget targetType;
}
