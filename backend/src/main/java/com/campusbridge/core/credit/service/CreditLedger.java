package com.campusbridge.core.credit.service;

import com.campusbridge.core.common.event.AccountRegistered;
import com.campusbridge.core.common.event.FirstVerificationApproved;
import com.campusbridge.core.credit.dto.view.CreditProfile;
import com.campusbridge.core.credit.enums.CreditEvent;

public interface CreditLedger {
    void registered(AccountRegistered event);
    void verified(FirstVerificationApproved event);
    CreditProfile profile(long userId);
    void complete(long requesterId, long providerId, long fulfillmentId, boolean rewardRequester);
    int apply(long userId, Long counterpartyId, CreditEvent event, long sourceId);
}
