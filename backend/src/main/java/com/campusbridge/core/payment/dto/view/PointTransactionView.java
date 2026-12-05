package com.campusbridge.core.payment.dto.view;

import com.campusbridge.core.payment.entity.PointTransaction;
import java.time.LocalDateTime;

public record PointTransactionView(long id, Long paymentOrderId, PointTransaction.Type type, int balanceDelta,
                                   int frozenDelta, int balanceAfter, int frozenAfter, String bizType, Long bizId,
                                   String remark, LocalDateTime createdAt) {
    public static PointTransactionView from(PointTransaction row) {
        return new PointTransactionView(row.id(), row.paymentOrderId(), row.type(), row.balanceDelta(),
                row.frozenDelta(), row.balanceAfter(), row.frozenAfter(), row.bizType(), row.bizId(), row.remark(),
                row.createdAt());
    }
}
