package com.campusbridge.core.account.service.impl;

import com.campusbridge.core.account.event.AccountSessionsInvalidated;
import com.campusbridge.core.account.mapper.UserMapper;
import com.campusbridge.core.account.service.AccountAdminService;
import com.campusbridge.core.common.BusinessException;
import com.campusbridge.core.common.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AccountAdminServiceImpl implements AccountAdminService {
    private final UserMapper users;
    private final ApplicationEventPublisher events;

    @Override
    @Transactional
    public void disable(long userId) {
        if (users.selectByIdForUpdate(userId) == null) {
            throw new BusinessException(ErrorCode.USER_NOT_FOUND);
        }
        if (users.disable(userId) == 1) {
            events.publishEvent(new AccountSessionsInvalidated(userId, null));
        }
    }
}
