package com.campusbridge.task.dto.query;

import com.campusbridge.task.enums.ApplicationStatus;
import jakarta.validation.constraints.Positive;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class MyApplicationQuery extends TaskRecordQuery {
    private ApplicationStatus status;
    @Positive
    private Long taskId;
}
