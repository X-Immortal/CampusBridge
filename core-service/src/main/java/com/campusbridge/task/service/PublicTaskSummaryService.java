package com.campusbridge.task.service;

import com.campusbridge.common.page.PagedResult;
import com.campusbridge.task.dto.view.PublicTaskSummary;

public interface PublicTaskSummaryService {
    PagedResult<PublicTaskSummary> list(long requesterId, int page, int size);
}
