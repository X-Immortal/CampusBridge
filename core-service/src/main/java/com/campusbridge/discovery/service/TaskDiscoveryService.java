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

public interface TaskDiscoveryService {
    PagedResult<TaskListItemView> listTasks(TaskQuery query, Long viewer);

    PagedResult<TaskListItemView> listMyTasks(long userId, MyTaskQuery query);

    TaskDetailView getTaskDetail(long taskId, Long viewer);

    List<TaskCandidateView> listApplications(long userId, long taskId);

    List<MyTaskApplicationView> listMyApplications(long userId);

    PagedResult<MyTaskApplicationView> applicationPage(long userId, MyApplicationQuery query);
}
