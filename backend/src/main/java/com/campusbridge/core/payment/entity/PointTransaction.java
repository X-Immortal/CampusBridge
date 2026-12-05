package com.campusbridge.core.payment.entity;

import java.time.LocalDateTime;

public record PointTransaction(long id, Long paymentOrderId, Type type, int balanceDelta, int frozenDelta,
                               int balanceAfter, int frozenAfter, String bizType, Long bizId,
                               String remark, LocalDateTime createdAt) {
    public enum Type { INITIAL_VERIFICATION, DAILY_CHECK_IN, ESCROW_FREEZE, ESCROW_SETTLE, ESCROW_REFUND }
}
