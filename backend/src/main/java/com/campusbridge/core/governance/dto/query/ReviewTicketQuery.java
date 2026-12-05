package com.campusbridge.core.governance.dto.query;

import com.campusbridge.core.common.PageQuery;
import com.campusbridge.core.common.spi.ContentTarget;
import com.campusbridge.core.governance.enums.TicketStatus;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ReviewTicketQuery extends PageQuery {
    private TicketStatus status;
    private ContentTarget targetType;
}
