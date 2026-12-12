package com.campusbridge.task.enums;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
@Schema(description = "履约争议裁决结果")
public enum DisputeRuling {
    FAVOR_PROVIDER(FulfillmentStatus.DISPUTE_COMPLETED, null),
    PROVIDER_BREACH(FulfillmentStatus.TERMINATED_PROVIDER_BREACH, FulfillmentRole.PROVIDER),
    REQUESTER_BREACH_SETTLED(FulfillmentStatus.DISPUTE_COMPLETED, FulfillmentRole.REQUESTER),
    REQUESTER_BREACH_REFUNDED(FulfillmentStatus.TERMINATED_REQUESTER_BREACH, FulfillmentRole.REQUESTER);

    private final FulfillmentStatus terminalStatus;
    private final FulfillmentRole liableRole;

    public boolean rewardsRequester() {
        return liableRole == null;
    }
}
