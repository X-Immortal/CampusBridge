package com.campusbridge.discovery.service.impl;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campusbridge.common.page.PageQuery;
import com.campusbridge.common.page.PagedResult;
import com.campusbridge.discovery.dto.view.FrozenTaskView;
import com.campusbridge.discovery.mapper.PersonalLedgerMapper;
import com.campusbridge.discovery.service.PersonalLedgerService;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
public class PersonalLedgerServiceImpl implements PersonalLedgerService {
    private final PersonalLedgerMapper ledger;

    @Override
    public PagedResult<FrozenTaskView> frozenTasks(UUID viewer, PageQuery query) {
        var page = ledger.frozenTasks(new Page<>(query.getPage(), query.getSize()), viewer);
        return new PagedResult<>(page.getRecords(), query.getPage(), query.getSize(), page.getTotal());
    }
}
