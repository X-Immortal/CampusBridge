package com.campusbridge.task.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campusbridge.task.dto.query.TaskRecordQuery;
import com.campusbridge.task.entity.TaskDraft;
import com.campusbridge.task.enums.RecordTimeSort;
import java.util.List;
import java.util.UUID;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface TaskDraftMapper extends BaseMapper<TaskDraft> {
    default List<TaskDraft> selectOwned(UUID requesterId) {
        return selectList(Wrappers.<TaskDraft>lambdaQuery()
                .eq(TaskDraft::getRequesterId, requesterId)
                .orderByDesc(TaskDraft::getUpdatedAt, TaskDraft::getId));
    }

    default Page<TaskDraft> selectOwnedPage(UUID requesterId, TaskRecordQuery query) {
        String keyword = query.getKeyword();
        return selectPage(new Page<>(query.getPage(), query.getSize()), Wrappers.<TaskDraft>lambdaQuery()
                .eq(TaskDraft::getRequesterId, requesterId)
                .and(keyword != null && !keyword.isBlank(), filter -> filter
                        .like(TaskDraft::getTitle, keyword).or().like(TaskDraft::getDescription, keyword))
                .orderBy(true, query.getSortBy() == RecordTimeSort.OLDEST, TaskDraft::getUpdatedAt, TaskDraft::getId));
    }

    default TaskDraft selectOwned(UUID requesterId, UUID draftId, boolean lock) {
        return selectOne(Wrappers.<TaskDraft>lambdaQuery()
                .eq(TaskDraft::getId, draftId)
                .eq(TaskDraft::getRequesterId, requesterId)
                .last(lock, "FOR UPDATE"));
    }
}
