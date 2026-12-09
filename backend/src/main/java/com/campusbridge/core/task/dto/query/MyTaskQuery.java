package com.campusbridge.core.task.dto.query;

import com.campusbridge.core.task.enums.FulfillmentRole;
import com.campusbridge.core.task.enums.TaskStatus;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class MyTaskQuery extends TaskQuery {
    private TaskStatus status;
    private FulfillmentRole role;
}
