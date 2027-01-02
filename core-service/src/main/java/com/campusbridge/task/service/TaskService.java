package com.campusbridge.task.service;

import com.campusbridge.common.enums.Campus;
import com.campusbridge.common.page.PageQuery;
import com.campusbridge.common.page.PagedResult;
import com.campusbridge.task.dto.query.MyTaskQuery;
import com.campusbridge.task.dto.query.TaskQuery;
import com.campusbridge.task.dto.request.CreateTaskRequest;
import com.campusbridge.task.dto.request.EditTaskRequest;
import com.campusbridge.task.dto.view.TaskOverviewItem;
import com.campusbridge.task.dto.view.TaskView;
import com.campusbridge.task.enums.RewardType;
import com.campusbridge.task.enums.TaskCategory;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

public interface TaskService {
    TaskView createTask(UUID requesterId, CreateTaskRequest request);

    PagedResult<TaskView> listTasks(TaskQuery query, UUID viewer);

    List<TaskView> recruitingCandidates(int limit);

    List<TaskCategory> preferredCategories(UUID userId, int limit);

    List<RewardType> preferredRewards(UUID userId, int limit);

    List<Campus> preferredCampuses(UUID userId, int limit);

    PagedResult<TaskView> listMyTasks(UUID userId, MyTaskQuery query);

    long pendingCount(UUID userId);

    PagedResult<TaskOverviewItem> pending(UUID userId, PageQuery query);

    default TaskView getTaskDetail(UUID taskId) {
        return getTaskDetail(taskId, null);
    }

    TaskView getTaskDetail(UUID taskId, UUID currentUserId);

    TaskView edit(UUID user, UUID id, EditTaskRequest form);
    TaskView extend(UUID user, UUID id, LocalDateTime deadline);
    TaskView cancelTask(UUID operatorId, UUID taskId);
}
