package com.campusbridge.task.service;

import com.campusbridge.common.page.PagedResult;
import com.campusbridge.task.dto.query.TaskRecordQuery;
import com.campusbridge.task.dto.request.CreateTaskRequest;
import com.campusbridge.task.dto.request.SaveTaskDraftRequest;
import com.campusbridge.task.dto.view.TaskDraftView;
import com.campusbridge.task.dto.view.TaskView;
import java.util.List;

public interface TaskDraftService {
    List<TaskDraftView> list(long requesterId);

    PagedResult<TaskDraftView> page(long requesterId, TaskRecordQuery query);

    TaskDraftView get(long requesterId, long draftId);

    TaskDraftView create(long requesterId, SaveTaskDraftRequest request);

    TaskDraftView update(long requesterId, long draftId, int draftVersion, SaveTaskDraftRequest request);

    void delete(long requesterId, long draftId, int draftVersion);

    TaskView publish(long requesterId, long draftId, int draftVersion, CreateTaskRequest request);
}
