package com.campusbridge.task.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.campusbridge.task.entity.TaskNegotiation;
import com.campusbridge.task.enums.NegotiationStatus;
import java.util.List;
import java.util.UUID;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface TaskNegotiationMapper extends BaseMapper<TaskNegotiation> {
    @Select("SELECT * FROM task_negotiations WHERE pending_task_id=#{id} FOR UPDATE")
    TaskNegotiation lockPending(UUID id);

    default List<TaskNegotiation> listForTask(UUID id) {
        return selectList(Wrappers.<TaskNegotiation>lambdaQuery()
                .eq(TaskNegotiation::getTaskId, id).orderByDesc(TaskNegotiation::getCreatedAt, TaskNegotiation::getId));
    }

    default int resolve(TaskNegotiation row) {
        return update(row, Wrappers.<TaskNegotiation>lambdaUpdate()
                .eq(TaskNegotiation::getId, row.getId())
                .eq(TaskNegotiation::getStatus, NegotiationStatus.PENDING));
    }
}
