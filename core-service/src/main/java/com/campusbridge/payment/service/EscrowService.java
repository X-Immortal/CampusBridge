package com.campusbridge.payment.service;

import com.campusbridge.payment.enums.EscrowStatus;

public interface EscrowService {
    EscrowStatus status(long taskId);

    void freeze(long taskId, long payerId, int amountYuan);
    void settle(long taskId, long payeeId);
    void refund(long taskId);
}
