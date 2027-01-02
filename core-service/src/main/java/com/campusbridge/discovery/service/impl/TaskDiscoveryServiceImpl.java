package com.campusbridge.discovery.service.impl;

import com.campusbridge.common.page.PagedResult;
import com.campusbridge.discovery.dto.view.MyTaskApplicationView;
import com.campusbridge.discovery.dto.view.TaskCandidateView;
import com.campusbridge.discovery.dto.view.TaskDetailView;
import com.campusbridge.discovery.dto.view.TaskListItemView;
import com.campusbridge.discovery.service.TaskDiscoveryService;
import com.campusbridge.discovery.service.TaskReputations;
import com.campusbridge.task.dto.query.MyApplicationQuery;
import com.campusbridge.task.dto.query.MyTaskQuery;
import com.campusbridge.task.dto.query.TaskQuery;
import com.campusbridge.task.dto.view.TaskApplicationWithTask;
import com.campusbridge.task.dto.view.TaskView;
import com.campusbridge.task.enums.TaskRole;
import com.campusbridge.task.service.TaskApplicationService;
import com.campusbridge.task.service.TaskReadService;
import com.campusbridge.task.service.TaskService;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
public class TaskDiscoveryServiceImpl implements TaskDiscoveryService {
    private final TaskService tasks;
    private final TaskReadService records;
    private final TaskApplicationService applications;
    private final TaskReputations reputations;

    @Override
    public PagedResult<TaskListItemView> listTasks(TaskQuery query, UUID viewer) {
        return attach(tasks.listTasks(query, viewer));
    }

    @Override
    public PagedResult<TaskListItemView> listMyTasks(UUID userId, MyTaskQuery query) {
        return attach(tasks.listMyTasks(userId, query));
    }

    @Override
    public TaskDetailView getTaskDetail(UUID taskId, UUID viewer) {
        var task = tasks.getTaskDetail(taskId, viewer);
        var role = task.requesterId().equals(viewer) ? TaskRole.REQUESTER
                : viewer != null && viewer.equals(task.providerId()) ? TaskRole.PROVIDER : null;
        return new TaskDetailView(reputations.attach(List.of(task)).get(0), role,
                records.visibleRecord(taskId, viewer));
    }

    @Override
    public List<TaskCandidateView> listApplications(UUID userId, UUID taskId) {
        return reputations.attachCandidates(applications.listApplications(userId, taskId));
    }

    @Override
    public List<MyTaskApplicationView> listMyApplications(UUID userId) {
        return attachApplications(applications.listMyApplications(userId));
    }

    @Override
    public PagedResult<MyTaskApplicationView> applicationPage(UUID userId, MyApplicationQuery query) {
        var page = applications.applicationPage(userId, query);
        return new PagedResult<>(attachApplications(page.items()), page.page(), page.size(), page.total());
    }

    private List<MyTaskApplicationView> attachApplications(List<TaskApplicationWithTask> rows) {
        var visible = rows.stream().map(TaskApplicationWithTask::task).filter(Objects::nonNull).distinct().toList();
        var enriched = reputations.attach(visible).stream().collect(Collectors.toMap(
                item -> item.task().id(), MyTaskApplicationView.AppliedTaskView::from));
        return rows.stream().map(row -> new MyTaskApplicationView(row.application(),
                enriched.get(row.application().taskId()))).toList();
    }

    private PagedResult<TaskListItemView> attach(PagedResult<TaskView> page) {
        return new PagedResult<>(reputations.attach(page.items()), page.page(), page.size(), page.total());
    }
}
