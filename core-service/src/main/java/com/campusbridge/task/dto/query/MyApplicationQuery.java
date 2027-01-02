package com.campusbridge.task.dto.query;

import com.campusbridge.task.enums.ApplicationStatus;
import java.util.UUID;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class MyApplicationQuery extends TaskRecordQuery {
    private ApplicationStatus status;
    private UUID taskId;
}
