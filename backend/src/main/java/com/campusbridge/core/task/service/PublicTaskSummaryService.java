package com.campusbridge.core.task.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campusbridge.core.common.PagedResult;
import com.campusbridge.core.task.dto.view.PublicTaskSummary;
import com.campusbridge.core.task.mapper.PublicTaskSummaryMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class PublicTaskSummaryService {
    private final PublicTaskSummaryMapper tasks;

    @Transactional(readOnly = true)
    public PagedResult<PublicTaskSummary> list(long requesterId, int page, int size) {
        var rows = tasks.list(new Page<>(page, size), requesterId);
        return new PagedResult<>(rows.getRecords(), page, size, rows.getTotal());
    }
}
