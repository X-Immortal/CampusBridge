package com.campusbridge.payment.dto.view;

import com.campusbridge.payment.enums.PointBizType;
import com.campusbridge.payment.entity.PointTransaction;
import java.time.LocalDateTime;

public record PointTransactionView(long id, Long paymentOrderId, PointTransaction.Type type, int balanceDelta,
                                   int frozenDelta, int balanceAfter, int frozenAfter, PointBizType bizType, Long bizId,
                                   String remark, LocalDateTime createdAt) {
    public static PointTransactionView from(PointTransaction row) {
        return new PointTransactionView(row.getId(), row.getPaymentOrderId(), row.getType(),
                row.getBalanceDelta(), row.getFrozenDelta(), row.getBalanceAfter(), row.getFrozenAfter(),
                row.getBizType(), row.getBizId(), row.getRemark(), row.getCreatedAt());
    }
}
