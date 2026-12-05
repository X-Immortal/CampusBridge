package com.campusbridge.core.task.service;

import com.campusbridge.core.task.dto.view.TaskDetailView;

public interface TaskDetailService {
    TaskDetailView getTaskDetail(Long taskId, Long viewer, Long fulfillmentId);
}
