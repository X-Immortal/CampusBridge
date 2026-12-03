package com.campusbridge.core.task.service;

import com.campusbridge.core.task.dto.query.TaskQuery;
import com.campusbridge.core.task.dto.request.CreateTaskRequest;
import com.campusbridge.core.task.dto.request.SaveTaskDraftRequest;
import com.campusbridge.core.task.dto.request.TaskStatusTransitionRequest;
import com.campusbridge.core.task.dto.request.UpdateTaskRequest;
import com.campusbridge.core.task.dto.view.TaskPageView;
import com.campusbridge.core.task.dto.view.TaskView;

public interface TaskService {
    TaskView createTask(Long requesterId, CreateTaskRequest request);

    TaskView transitionTaskStatus(
            Long operatorId,
            Long taskId,
            TaskStatusTransitionRequest request);

    TaskPageView listTasks(TaskQuery query);

    default TaskView getTaskDetail(Long taskId) {
        return getTaskDetail(taskId, null);
    }

    TaskView getTaskDetail(Long taskId, Long currentUserId);

    TaskView updateTask(Long operatorId, Long taskId, UpdateTaskRequest request);

    TaskView cancelTask(Long operatorId, Long taskId, String reason);

    TaskView withdrawFromTask(Long providerId, Long taskId, String reason);

    void deleteDraft(Long operatorId, Long taskId);

    TaskView saveDraft(Long requesterId, SaveTaskDraftRequest request);

    TaskView updateDraft(Long operatorId, Long taskId, SaveTaskDraftRequest request);

    TaskView resendTask(Long operatorId, Long taskId, CreateTaskRequest request);
}
