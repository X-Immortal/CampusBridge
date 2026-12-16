package com.campusbridge.discovery.dto.view;

import com.campusbridge.task.dto.view.TaskRecordView;
import com.campusbridge.task.enums.TaskRole;
import com.fasterxml.jackson.annotation.JsonUnwrapped;

public record TaskDetailView(@JsonUnwrapped TaskListItemView item, TaskRole myRole,
                             @JsonUnwrapped TaskRecordView record) {
}
