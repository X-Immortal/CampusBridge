package com.campusbridge.discovery.service;

import com.campusbridge.common.page.PagedResult;
import com.campusbridge.discovery.dto.view.MyTaskApplicationView;
import com.campusbridge.discovery.dto.view.TaskCandidateView;
import com.campusbridge.discovery.dto.view.TaskDetailView;
import com.campusbridge.discovery.dto.view.TaskListItemView;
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
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class TaskDiscoveryService {
    private final TaskService tasks;
    private final TaskReadService records;
    private final TaskApplicationService applications;
    private final TaskReputations reputations;

    public PagedResult<TaskListItemView> listTasks(TaskQuery query, Long viewer) {
        return attach(tasks.listTasks(query, viewer));
    }

    public PagedResult<TaskListItemView> listMyTasks(long userId, MyTaskQuery query) {
        return attach(tasks.listMyTasks(userId, query));
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public TaskDetailView getTaskDetail(long taskId, Long viewer) {
        var task = tasks.getTaskDetail(taskId, viewer);
        var role = task.requesterId().equals(viewer) ? TaskRole.REQUESTER
                : viewer != null && viewer.equals(task.providerId()) ? TaskRole.PROVIDER : null;
        return new TaskDetailView(reputations.attach(List.of(task)).get(0), role,
                records.visibleRecord(taskId, viewer));
    }

    public List<TaskCandidateView> listApplications(long userId, long taskId) {
        return reputations.attachCandidates(applications.listApplications(userId, taskId));
    }

    public List<MyTaskApplicationView> listMyApplications(long userId) {
        return attachApplications(applications.listMyApplications(userId));
    }

    public PagedResult<MyTaskApplicationView> applicationPage(long userId, MyApplicationQuery query) {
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
