package com.campusbridge.core.task.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.campusbridge.core.task.entity.TaskDraft;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface TaskDraftMapper extends BaseMapper<TaskDraft> {
    default List<TaskDraft> selectOwned(long requesterId) {
        return selectList(Wrappers.<TaskDraft>lambdaQuery()
                .eq(TaskDraft::getRequesterId, requesterId)
                .orderByDesc(TaskDraft::getUpdatedAt, TaskDraft::getId));
    }

    default TaskDraft selectOwned(long requesterId, long draftId, boolean lock) {
        return selectOne(Wrappers.<TaskDraft>lambdaQuery()
                .eq(TaskDraft::getId, draftId)
                .eq(TaskDraft::getRequesterId, requesterId)
                .last(lock, "FOR UPDATE"));
    }
}
