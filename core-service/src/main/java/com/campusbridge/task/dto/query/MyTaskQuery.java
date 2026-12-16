package com.campusbridge.task.dto.query;

import com.campusbridge.task.enums.TaskRole;
import com.campusbridge.task.enums.TaskStatus;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class MyTaskQuery extends TaskQuery {
    private TaskStatus status;
    private TaskRole role;
}
