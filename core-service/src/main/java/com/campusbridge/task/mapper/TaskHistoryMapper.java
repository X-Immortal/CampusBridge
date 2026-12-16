package com.campusbridge.task.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.campusbridge.task.entity.TaskHistory;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface TaskHistoryMapper extends BaseMapper<TaskHistory> {
    default List<TaskHistory> selectForTask(long taskId) {
        return selectList(Wrappers.<TaskHistory>lambdaQuery()
                .eq(TaskHistory::getTaskId, taskId)
                .orderByAsc(TaskHistory::getCreatedAt, TaskHistory::getId));
    }
}
