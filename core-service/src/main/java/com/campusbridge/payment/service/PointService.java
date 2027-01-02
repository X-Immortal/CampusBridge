package com.campusbridge.payment.service;

import com.campusbridge.common.page.PagedResult;
import com.campusbridge.common.event.AccountRegistered;
import com.campusbridge.common.event.FirstVerificationApproved;
import com.campusbridge.payment.dto.view.PointAccountView;
import com.campusbridge.payment.dto.view.PointTransactionView;
import java.util.UUID;

public interface PointService {
    void open(AccountRegistered event);
    void awardVerification(FirstVerificationApproved event);
    PointAccountView checkIn(UUID userId);
    PointAccountView account(UUID userId);
    PagedResult<PointTransactionView> transactions(UUID userId, UUID before, int page, int size);
}
