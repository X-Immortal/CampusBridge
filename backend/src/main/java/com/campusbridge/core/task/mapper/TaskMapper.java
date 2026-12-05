package com.campusbridge.core.task.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campusbridge.core.task.dto.query.MyTaskQuery;
import com.campusbridge.core.task.dto.query.TaskQuery;
import com.campusbridge.core.task.dto.view.PublicTaskSummary;
import com.campusbridge.core.task.dto.view.TaskView;
import com.campusbridge.core.task.entity.Task;
import com.campusbridge.core.task.enums.TaskStatus;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;
import java.util.Objects;

@Mapper
public interface TaskMapper extends BaseMapper<Task> {

    TaskView selectVisibleDetail(@Param("id") Long id, @Param("viewer") Long viewer);

    default Task selectByIdForUpdate(Long id) {
        return selectOne(Wrappers.<Task>lambdaQuery().eq(Task::getId, id).last("FOR UPDATE"));
    }

    Page<TaskView> selectRecruiting(Page<TaskView> page, @Param("query") TaskQuery query);

    Page<TaskView> selectWorkspace(Page<TaskView> page, @Param("viewer") long viewer,
                                   @Param("query") MyTaskQuery query);

    List<TaskView> selectRecommendedTasks(@Param("size") int size);

    default int updateFromStatus(Task task, TaskStatus expected) {
        return update(task, Wrappers.<Task>lambdaUpdate().eq(Task::getId, task.getId()).eq(Task::getStatus, expected));
    }

    default IPage<PublicTaskSummary> selectPublicSummaries(Page<Task> page, long userId) {
        var rows = selectPage(page, Wrappers.<Task>lambdaQuery()
                .select(Task::getId, Task::getTitle, Task::getCategory, Task::getStatus, Task::getRewardType,
                        Task::getDeadline)
                .eq(Task::getRequesterId, userId)
                .in(Task::getStatus, TaskStatus.OPEN, TaskStatus.IN_PROGRESS, TaskStatus.COMPLETED)
                .orderByDesc(Task::getCreatedAt, Task::getId));
        return rows.convert(task -> new PublicTaskSummary(task.getId(), task.getTitle(),
                Objects.toString(task.getCategory(), null), task.getStatus().name(),
                Objects.toString(task.getRewardType(), null), task.getDeadline()));
    }

    List<String> selectPreferredCampuses(
            @Param("userId") Long userId,
            @Param("limit") int limit);

}
