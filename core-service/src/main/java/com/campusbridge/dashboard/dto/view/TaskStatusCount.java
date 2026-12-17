package com.campusbridge.dashboard.dto.view;

import com.campusbridge.task.enums.TaskStatus;

public record TaskStatusCount(TaskStatus code, Long count) {
}
