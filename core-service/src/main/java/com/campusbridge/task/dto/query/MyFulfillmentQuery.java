package com.campusbridge.task.dto.query;

import com.campusbridge.task.enums.FulfillmentRole;
import com.campusbridge.task.enums.FulfillmentStatus;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class MyFulfillmentQuery extends TaskRecordQuery {
    private FulfillmentRole role;
    private FulfillmentStatus status;
}
