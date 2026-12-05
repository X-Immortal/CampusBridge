package com.campusbridge.core.task.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.campusbridge.core.task.entity.TaskHistory;
import com.campusbridge.core.task.enums.TaskHistoryEventType;
import java.time.LocalDateTime;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface TaskHistoryMapper extends BaseMapper<TaskHistory> {

    default List<TaskHistory> selectForDetail(Long taskId, Long fulfillmentId, boolean requester) {
        if (fulfillmentId == null && !requester) {
            return List.of();
        }
        return selectList(Wrappers.<TaskHistory>lambdaQuery()
                .eq(TaskHistory::getTaskId, taskId)
                .and(clause -> clause.eq(fulfillmentId != null, TaskHistory::getFulfillmentId, fulfillmentId)
                        .or(fulfillmentId != null && requester).isNull(requester, TaskHistory::getFulfillmentId))
                .orderByAsc(TaskHistory::getCreatedAt, TaskHistory::getId));
    }

    default int record(long taskId, Long fulfillmentId, String previous, String next, Long actor,
                       TaskHistoryEventType event, String note, LocalDateTime now) {
        return insert(new TaskHistory(null, taskId, fulfillmentId, previous, next, actor, event, note, now));
    }

    default int deleteByTaskId(Long taskId) {
        return delete(Wrappers.<TaskHistory>lambdaQuery().eq(TaskHistory::getTaskId, taskId));
    }
}
