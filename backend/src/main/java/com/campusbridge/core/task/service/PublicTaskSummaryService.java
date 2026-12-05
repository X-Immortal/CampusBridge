package com.campusbridge.core.task.service;

import com.campusbridge.core.common.PagedResult;
import com.campusbridge.core.task.dto.view.PublicTaskSummary;

public interface PublicTaskSummaryService {
    PagedResult<PublicTaskSummary> list(long requesterId, int page, int size);
}
