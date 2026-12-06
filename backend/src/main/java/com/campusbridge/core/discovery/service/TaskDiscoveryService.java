package com.campusbridge.core.discovery.service;

import com.campusbridge.core.common.PagedResult;
import com.campusbridge.core.discovery.dto.view.MyTaskApplicationView;
import com.campusbridge.core.discovery.dto.view.TaskCandidateView;
import com.campusbridge.core.discovery.dto.view.TaskDiscoveryDetailView;
import com.campusbridge.core.discovery.dto.view.TaskListItemView;
import com.campusbridge.core.review.dto.view.ReviewView;
import com.campusbridge.core.review.service.ReviewService;
import com.campusbridge.core.task.dto.query.MyTaskQuery;
import com.campusbridge.core.task.dto.query.TaskQuery;
import com.campusbridge.core.task.dto.view.TaskApplicationWithTask;
import com.campusbridge.core.task.dto.view.TaskView;
import com.campusbridge.core.task.service.TaskApplicationService;
import com.campusbridge.core.task.service.TaskDetailService;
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
    private final TaskDetailService details;
    private final TaskReputations reputations;
    private final ReviewService reviews;

    public PagedResult<TaskListItemView> listTasks(TaskQuery query, Long viewer) {
        return attach(tasks.listTasks(query, viewer));
    }

    public PagedResult<TaskListItemView> listMyTasks(long userId, MyTaskQuery query) {
        return attach(tasks.listMyTasks(userId, query));
    }

    public TaskDiscoveryDetailView getTaskDetail(long taskId, Long viewer, Long fulfillmentId) {
        var detail = details.getTaskDetail(taskId, viewer, fulfillmentId);
        var task = reputations.attach(List.of(detail.task())).get(0);
        var selected = detail.selectedFulfillmentId();
        var fulfillmentReviews = selected == null ? List.<ReviewView>of() : reviews.forFulfillment(selected);
        return new TaskDiscoveryDetailView(task, detail.completionProof(), detail.attachments(), detail.history(),
                fulfillmentReviews, detail.fulfillments(), selected, detail.submissions());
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
