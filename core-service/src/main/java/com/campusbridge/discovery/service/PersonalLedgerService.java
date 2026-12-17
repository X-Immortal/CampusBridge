package com.campusbridge.discovery.service;

import com.campusbridge.common.page.PageQuery;
import com.campusbridge.common.page.PagedResult;
import com.campusbridge.discovery.dto.view.FrozenTaskView;

public interface PersonalLedgerService {
    PagedResult<FrozenTaskView> frozenTasks(long viewer, PageQuery query);
}
