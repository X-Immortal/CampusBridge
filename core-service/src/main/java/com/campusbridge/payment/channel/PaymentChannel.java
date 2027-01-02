package com.campusbridge.payment.channel;

import com.campusbridge.payment.entity.PaymentOrder;
import java.util.UUID;

public interface PaymentChannel {
    PaymentOrder.Channel channel();
    void freeze(PaymentOrder order);
    void settle(PaymentOrder order, UUID payeeId);
    void refund(PaymentOrder order);
}
