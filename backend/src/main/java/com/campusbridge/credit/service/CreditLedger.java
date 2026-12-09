package com.campusbridge.credit.service;

import com.campusbridge.common.event.AccountRegistered;
import com.campusbridge.common.event.FirstVerificationApproved;
import com.campusbridge.credit.dto.view.CreditProfile;
import com.campusbridge.credit.enums.CreditEvent;
import java.util.Collection;
import java.util.Map;

public interface CreditLedger {
    void registered(AccountRegistered event);
    void verified(FirstVerificationApproved event);
    CreditProfile profile(long userId);
    Map<Long, CreditProfile> profiles(Collection<Long> userIds);
    void complete(long requesterId, long providerId, long fulfillmentId, boolean rewardRequester);
    int apply(long userId, Long counterpartyId, CreditEvent event, long sourceId);
}
