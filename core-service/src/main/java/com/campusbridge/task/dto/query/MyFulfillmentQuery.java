package com.campusbridge.task.dto.query;

import com.campusbridge.common.page.PageQuery;
import com.campusbridge.task.enums.FulfillmentRole;
import com.campusbridge.task.enums.FulfillmentStatus;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class MyFulfillmentQuery extends PageQuery {
    private FulfillmentRole role;
    private FulfillmentStatus status;
    private String keyword;
}
