package com.campusbridge.discovery.service;

import com.campusbridge.common.page.PageQuery;
import com.campusbridge.common.page.PagedResult;
import com.campusbridge.discovery.dto.view.FrozenTaskView;
import java.util.UUID;

public interface PersonalLedgerService {
    PagedResult<FrozenTaskView> frozenTasks(UUID viewer, PageQuery query);
}
