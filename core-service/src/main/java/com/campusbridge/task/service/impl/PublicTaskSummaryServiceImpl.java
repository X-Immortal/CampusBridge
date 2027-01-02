package com.campusbridge.task.service.impl;

import com.campusbridge.task.service.PublicTaskSummaryService;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campusbridge.common.page.PagedResult;
import com.campusbridge.task.dto.view.PublicTaskSummary;
import com.campusbridge.task.mapper.TaskMapper;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class PublicTaskSummaryServiceImpl implements PublicTaskSummaryService {
    private final TaskMapper tasks;

    @Override
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public PagedResult<PublicTaskSummary> list(UUID requesterId, int page, int size) {
        var rows = tasks.selectPublicSummaries(new Page<>(page, size), requesterId);
        return new PagedResult<>(rows.getRecords(), page, size, rows.getTotal());
    }
}
