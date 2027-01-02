package com.campusbridge.task.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.campusbridge.task.entity.TaskHistory;
import java.util.List;
import java.util.UUID;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface TaskHistoryMapper extends BaseMapper<TaskHistory> {
    @Select("""
            SELECT COUNT(*) FROM task_histories
            WHERE task_id=#{taskId} AND event_type='DISPUTE_EVIDENCE_ADDED'
            """)
    long evidenceVersion(UUID taskId);

    default List<TaskHistory> selectForTask(UUID taskId) {
        return selectList(Wrappers.<TaskHistory>lambdaQuery()
                .eq(TaskHistory::getTaskId, taskId)
                .orderByAsc(TaskHistory::getCreatedAt, TaskHistory::getId));
    }
}
