package com.campusbridge.payment.service;


public interface EscrowService {
    void freeze(long taskId, long payerId, int amountYuan);
    void settle(long taskId, long payeeId);
    void refund(long taskId);
}
