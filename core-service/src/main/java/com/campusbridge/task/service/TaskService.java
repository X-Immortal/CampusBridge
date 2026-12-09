package com.campusbridge.task.service;

import com.campusbridge.task.dto.query.MyTaskQuery;
import com.campusbridge.task.dto.query.TaskQuery;
import com.campusbridge.task.dto.request.CreateTaskRequest;
import com.campusbridge.common.page.PagedResult;
import com.campusbridge.task.dto.view.TaskView;
import com.campusbridge.task.enums.RewardType;
import com.campusbridge.task.enums.TaskCategory;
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

    TaskView cancelTask(Long operatorId, Long taskId);
}
