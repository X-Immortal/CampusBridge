package com.campusbridge.core.payment.entity;

public record PaymentOrder(long id, long taskId, long payerId, Long payeeId, int amount,
                           State status, Channel channel) {
    public enum State { FROZEN, SETTLED, REFUNDED }
    public enum Channel { POINT }
}
