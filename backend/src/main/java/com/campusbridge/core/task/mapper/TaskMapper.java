package com.campusbridge.core.task.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campusbridge.core.task.dto.query.MyTaskQuery;
import com.campusbridge.core.task.dto.query.TaskQuery;
import com.campusbridge.core.task.dto.view.TaskView;
import com.campusbridge.core.task.entity.Task;
import com.campusbridge.core.task.enums.TaskStatus;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface TaskMapper extends BaseMapper<Task> {

    TaskView selectVisibleDetail(@Param("id") Long id, @Param("viewer") Long viewer);

    default Task selectByIdForUpdate(Long id) {
        return selectOne(Wrappers.<Task>lambdaQuery().eq(Task::getId, id).last("FOR UPDATE"));
    }

    Page<TaskView> selectRecruiting(Page<TaskView> page, @Param("query") TaskQuery query);

    Page<TaskView> selectWorkspace(Page<TaskView> page, @Param("viewer") long viewer,
                                   @Param("query") MyTaskQuery query);

    List<TaskView> selectRecommendedTasks(
            @Param("status") TaskStatus status,
            @Param("size") Integer size);

    List<String> selectPreferredCampuses(
            @Param("userId") Long userId,
            @Param("limit") int limit);

}
