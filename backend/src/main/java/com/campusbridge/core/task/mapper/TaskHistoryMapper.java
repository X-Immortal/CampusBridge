package com.campusbridge.core.task.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.campusbridge.core.task.entity.TaskHistory;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface TaskHistoryMapper extends BaseMapper<TaskHistory> {

    @Select("""
            SELECT * FROM task_histories WHERE task_id = #{taskId}
              AND (fulfillment_id = #{fulfillmentId} OR (#{requester} AND fulfillment_id IS NULL))
            ORDER BY created_at, id
            """)
    List<TaskHistory> selectForDetail(Long taskId, Long fulfillmentId, boolean requester);

    default int deleteByTaskId(Long taskId) {
        return delete(Wrappers.<TaskHistory>lambdaQuery().eq(TaskHistory::getTaskId, taskId));
    }
}
