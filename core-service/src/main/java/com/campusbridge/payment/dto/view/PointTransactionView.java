package com.campusbridge.payment.dto.view;

import com.campusbridge.payment.entity.PointTransaction;
import com.campusbridge.payment.enums.PointBizType;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDateTime;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

public record PointTransactionView(UUID id, @Nullable UUID paymentOrderId, PointTransaction.Type type,
                                   int balanceDelta, int frozenDelta, int balanceAfter, int frozenAfter,
                                   @Schema(enumAsRef = true) @Nullable PointBizType bizType, @Nullable UUID bizId,
                                   String remark, LocalDateTime createdAt) {
    public static PointTransactionView from(PointTransaction row) {
        return new PointTransactionView(row.getId(), row.getPaymentOrderId(), row.getType(),
                row.getBalanceDelta(), row.getFrozenDelta(), row.getBalanceAfter(), row.getFrozenAfter(),
                row.getBizType(), row.getBizId(), row.getRemark(), row.getCreatedAt());
    }
}
