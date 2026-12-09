package com.campusbridge.core.payment.service;

import com.campusbridge.core.common.PagedResult;
import com.campusbridge.core.common.event.AccountRegistered;
import com.campusbridge.core.common.event.FirstVerificationApproved;
import com.campusbridge.core.payment.dto.view.PointAccountView;
import com.campusbridge.core.payment.dto.view.PointTransactionView;

public interface PointService {
    void open(AccountRegistered event);
    void awardVerification(FirstVerificationApproved event);
    PointAccountView checkIn(long userId);
    PointAccountView account(long userId);
    PagedResult<PointTransactionView> transactions(long userId, Long before, int page, int size);
}
