package com.campusbridge.core.task.service;

import com.campusbridge.core.task.dto.request.CreateTaskRequest;
import com.campusbridge.core.task.dto.request.SaveTaskDraftRequest;
import com.campusbridge.core.task.dto.view.TaskDraftView;
import com.campusbridge.core.task.dto.view.TaskView;
import java.util.List;

public interface TaskDraftService {
    List<TaskDraftView> list(long requesterId);

    TaskDraftView get(long requesterId, long draftId);

    TaskDraftView create(long requesterId, SaveTaskDraftRequest request);

    TaskDraftView update(long requesterId, long draftId, SaveTaskDraftRequest request);

    void delete(long requesterId, long draftId);

    TaskView publish(long requesterId, long draftId, CreateTaskRequest request);
}
