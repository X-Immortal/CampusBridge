package com.campusbridge.task.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.campusbridge.task.entity.TaskHistory;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface TaskHistoryMapper extends BaseMapper<TaskHistory> {
    @Select("""
            SELECT COALESCE(MAX(id), 0) FROM task_histories
            WHERE task_id=#{taskId} AND event_type='DISPUTE_EVIDENCE_ADDED'
            """)
    long latestEvidenceId(long taskId);

    default List<TaskHistory> selectForTask(long taskId) {
        return selectList(Wrappers.<TaskHistory>lambdaQuery()
                .eq(TaskHistory::getTaskId, taskId)
                .orderByAsc(TaskHistory::getCreatedAt, TaskHistory::getId));
    }
}
