package com.campusbridge.core.service;

import com.campusbridge.core.dto.view.TaskDetailView;

public interface TaskDetailService {
    TaskDetailView getTaskDetail(Long taskId, Long currentUserId);
}
