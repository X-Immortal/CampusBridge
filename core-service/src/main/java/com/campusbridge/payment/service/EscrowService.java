package com.campusbridge.payment.service;

import com.campusbridge.payment.enums.EscrowStatus;
import java.util.UUID;

public interface EscrowService {
    EscrowStatus status(UUID taskId);

    void freeze(UUID taskId, UUID payerId, int amountYuan);
    void settle(UUID taskId, UUID payeeId);
    void refund(UUID taskId);
}
