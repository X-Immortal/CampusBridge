package com.campusbridge.core.task.service;

import com.campusbridge.core.task.dto.query.MyTaskQuery;
import com.campusbridge.core.task.dto.query.TaskQuery;
import com.campusbridge.core.task.dto.request.CreateTaskRequest;
import com.campusbridge.core.common.PagedResult;
import com.campusbridge.core.task.dto.view.TaskView;
import com.campusbridge.core.task.enums.RewardType;
import com.campusbridge.core.task.enums.TaskCategory;
import java.util.List;

public interface TaskService {
    TaskView createTask(Long requesterId, CreateTaskRequest request);

    PagedResult<TaskView> listTasks(TaskQuery query, Long viewer);

    List<TaskView> recruitingCandidates(int limit);

    List<TaskCategory> preferredCategories(long userId, int limit);

    List<RewardType> preferredRewards(long userId, int limit);

    List<String> preferredCampuses(long userId, int limit);

    PagedResult<TaskView> listMyTasks(long userId, MyTaskQuery query);

    default TaskView getTaskDetail(Long taskId) {
        return getTaskDetail(taskId, null);
    }

    TaskView getTaskDetail(Long taskId, Long currentUserId);

    TaskView cancelTask(Long operatorId, Long taskId, String reason);
}
