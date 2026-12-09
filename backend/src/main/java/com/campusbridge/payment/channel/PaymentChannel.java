package com.campusbridge.payment.channel;

import com.campusbridge.payment.entity.PaymentOrder;

public interface PaymentChannel {
    PaymentOrder.Channel channel();
    void freeze(PaymentOrder order);
    void settle(PaymentOrder order, long payeeId);
    void refund(PaymentOrder order);
}
