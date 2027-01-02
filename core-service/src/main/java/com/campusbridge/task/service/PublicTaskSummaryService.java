package com.campusbridge.task.service;

import com.campusbridge.common.page.PagedResult;
import com.campusbridge.task.dto.view.PublicTaskSummary;
import java.util.UUID;

public interface PublicTaskSummaryService {
    PagedResult<PublicTaskSummary> list(UUID requesterId, int page, int size);
}
