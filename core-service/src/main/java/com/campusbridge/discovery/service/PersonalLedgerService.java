package com.campusbridge.discovery.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campusbridge.common.page.PageQuery;
import com.campusbridge.common.page.PagedResult;
import com.campusbridge.discovery.dto.view.CreditHistoryView;
import com.campusbridge.discovery.dto.view.FrozenTaskView;
import com.campusbridge.discovery.mapper.PersonalLedgerMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class PersonalLedgerService {
    private final PersonalLedgerMapper ledger;

    public PagedResult<FrozenTaskView> frozenTasks(long viewer, PageQuery query) {
        var page = ledger.frozenTasks(new Page<>(query.getPage(), query.getSize()), viewer);
        return new PagedResult<>(page.getRecords(), query.getPage(), query.getSize(), page.getTotal());
    }

    public PagedResult<CreditHistoryView> creditHistory(long viewer, PageQuery query) {
        var page = ledger.creditHistory(new Page<>(query.getPage(), query.getSize()), viewer);
        return new PagedResult<>(page.getRecords(), query.getPage(), query.getSize(), page.getTotal());
    }
}
