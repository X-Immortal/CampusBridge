package com.campusbridge.core.discovery.service;

import com.campusbridge.core.common.PagedResult;
import com.campusbridge.core.discovery.dto.view.MyTaskApplicationView;
import com.campusbridge.core.discovery.dto.view.TaskCandidateView;
import com.campusbridge.core.discovery.dto.view.TaskListItemView;
import com.campusbridge.core.task.dto.query.MyTaskQuery;
import com.campusbridge.core.task.dto.query.TaskQuery;
import com.campusbridge.core.task.dto.view.TaskApplicationWithTask;
import com.campusbridge.core.task.dto.view.TaskView;
import com.campusbridge.core.task.service.TaskApplicationService;
import com.campusbridge.core.task.service.TaskService;
import java.util.List;
import java.util.stream.IntStream;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class TaskDiscoveryService {
    private final TaskService tasks;
    private final TaskApplicationService applications;
    private final TaskReputations reputations;

    public PagedResult<TaskListItemView> listTasks(TaskQuery query, Long viewer) {
        return attach(tasks.listTasks(query, viewer));
    }

    public PagedResult<TaskListItemView> listMyTasks(long userId, MyTaskQuery query) {
        return attach(tasks.listMyTasks(userId, query));
    }

    public TaskListItemView getTaskDetail(long taskId, Long viewer) {
        return reputations.attach(List.of(tasks.getTaskDetail(taskId, viewer))).get(0);
    }

    public List<TaskCandidateView> listApplications(long userId, long taskId) {
        return reputations.attachCandidates(applications.listApplications(userId, taskId));
    }

    public List<MyTaskApplicationView> listMyApplications(long userId) {
        var rows = applications.listMyApplications(userId);
        var enriched = reputations.attach(rows.stream().map(TaskApplicationWithTask::task).toList());
        return IntStream.range(0, rows.size())
                .mapToObj(i -> new MyTaskApplicationView(rows.get(i).application(),
                        MyTaskApplicationView.AppliedTaskView.from(enriched.get(i))))
                .toList();
    }

    private PagedResult<TaskListItemView> attach(PagedResult<TaskView> page) {
        return new PagedResult<>(reputations.attach(page.items()), page.page(), page.size(), page.total());
    }
}
