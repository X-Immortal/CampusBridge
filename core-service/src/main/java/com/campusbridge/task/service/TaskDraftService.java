package com.campusbridge.task.service;

import com.campusbridge.common.page.PagedResult;
import com.campusbridge.task.dto.query.TaskRecordQuery;
import com.campusbridge.task.dto.request.CreateTaskRequest;
import com.campusbridge.task.dto.request.SaveTaskDraftRequest;
import com.campusbridge.task.dto.view.TaskDraftView;
import com.campusbridge.task.dto.view.TaskView;
import java.util.List;
import java.util.UUID;

public interface TaskDraftService {
    List<TaskDraftView> list(UUID requesterId);

    PagedResult<TaskDraftView> page(UUID requesterId, TaskRecordQuery query);

    TaskDraftView get(UUID requesterId, UUID draftId);

    TaskDraftView create(UUID requesterId, SaveTaskDraftRequest request);

    TaskDraftView update(UUID requesterId, UUID draftId, int draftVersion, SaveTaskDraftRequest request);

    void delete(UUID requesterId, UUID draftId, int draftVersion);

    TaskView publish(UUID requesterId, UUID draftId, int draftVersion, CreateTaskRequest request);
}
