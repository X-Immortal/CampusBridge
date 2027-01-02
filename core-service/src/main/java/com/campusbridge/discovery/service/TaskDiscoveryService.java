package com.campusbridge.discovery.service;

import com.campusbridge.common.page.PagedResult;
import com.campusbridge.discovery.dto.view.MyTaskApplicationView;
import com.campusbridge.discovery.dto.view.TaskCandidateView;
import com.campusbridge.discovery.dto.view.TaskDetailView;
import com.campusbridge.discovery.dto.view.TaskListItemView;
import com.campusbridge.task.dto.query.MyApplicationQuery;
import com.campusbridge.task.dto.query.MyTaskQuery;
import com.campusbridge.task.dto.query.TaskQuery;
import java.util.List;
import java.util.UUID;

public interface TaskDiscoveryService {
    PagedResult<TaskListItemView> listTasks(TaskQuery query, UUID viewer);

    PagedResult<TaskListItemView> listMyTasks(UUID userId, MyTaskQuery query);

    TaskDetailView getTaskDetail(UUID taskId, UUID viewer);

    List<TaskCandidateView> listApplications(UUID userId, UUID taskId);

    List<MyTaskApplicationView> listMyApplications(UUID userId);

    PagedResult<MyTaskApplicationView> applicationPage(UUID userId, MyApplicationQuery query);
}
