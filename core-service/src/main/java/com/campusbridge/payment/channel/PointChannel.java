package com.campusbridge.payment.channel;

import com.campusbridge.common.store.OrderedUserPair;
import com.campusbridge.payment.enums.PointBizType;
import com.campusbridge.common.error.BusinessException;
import com.campusbridge.common.error.ErrorCode;
import com.campusbridge.payment.entity.PaymentOrder;
import com.campusbridge.payment.entity.PointAccount;
import com.campusbridge.payment.entity.PointTransaction.Type;
import com.campusbridge.payment.entity.PointTransaction;
import com.campusbridge.payment.mapper.PointAccountMapper;
import com.campusbridge.payment.mapper.PointTransactionMapper;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class PointChannel implements PaymentChannel {
    private static final int POINTS_PER_YUAN = 1;

    private final PointAccountMapper accounts;
    private final PointTransactionMapper transactions;

    @Override
    public PaymentOrder.Channel channel() {
        return PaymentOrder.Channel.POINT;
    }

    @Override
    public void freeze(PaymentOrder order) {
        int points = toPoints(order);
        change(lock(order.getPayerId()), -points, points, Type.ESCROW_FREEZE, order.getId(),
                PointBizType.TASK, order.getBizId(), "发布任务冻结");
    }

    @Override
    public void refund(PaymentOrder order) {
        int points = toPoints(order);
        change(lock(order.getPayerId()), points, -points, Type.ESCROW_REFUND, order.getId(),
                PointBizType.TASK, order.getBizId(), "任务取消退回");
    }

    @Override
    public void settle(PaymentOrder order, UUID payeeId) {
        int points = toPoints(order);
        UUID payerId = order.getPayerId();
        var pair = new OrderedUserPair(payerId, payeeId);
        PointAccount first = lock(pair.first());
        PointAccount second = lock(pair.second());
        change(first.userId().equals(payerId) ? first : second, 0, -points, Type.ESCROW_SETTLE,
                order.getId(), PointBizType.TASK, order.getBizId(), "任务完成结算");
        change(first.userId().equals(payeeId) ? first : second, points, 0, Type.ESCROW_SETTLE,
                order.getId(), PointBizType.TASK, order.getBizId(), "任务报酬到账");
    }

    private int toPoints(PaymentOrder order) {
        return Math.multiplyExact(order.getAmount(), POINTS_PER_YUAN);
    }

    public PointAccount lock(UUID userId) {
        PointAccount account = accounts.lockAccount(userId);
        if (account == null) {
            throw new BusinessException(ErrorCode.RESOURCE_CONFLICT, "积分账户不存在");
        }
        return account;
    }

    public PointAccount change(PointAccount before, int delta, int frozenDelta, Type type, UUID orderId,
                               PointBizType bizType, UUID bizId, String remark) {
        long balance = (long) before.balance() + delta;
        long frozen = (long) before.frozenBalance() + frozenDelta;
        if (balance < 0 || frozen < 0) {
            String message = switch (type) {
                case ESCROW_FREEZE -> "可用积分不足，请调低报酬金额";
                case ESCROW_REFUND -> "暂时无法退款，请查看任务和积分明细";
                default -> "暂时无法结算，请查看任务和积分明细";
            };
            throw new BusinessException(ErrorCode.INSUFFICIENT_POINTS, message);
        }
        var after = new PointAccount(before.userId(), Math.toIntExact(balance), Math.toIntExact(frozen));
        var record = new PointTransaction();
        record.setUserId(after.userId());
        record.setPaymentOrderId(orderId);
        record.setType(type);
        record.setBalanceDelta(delta);
        record.setFrozenDelta(frozenDelta);
        record.setBalanceAfter(after.balance());
        record.setFrozenAfter(after.frozenBalance());
        record.setBizType(bizType);
        record.setBizId(bizId);
        record.setRemark(remark);
        if (accounts.updateAccount(after) != 1 || transactions.insert(record) != 1) {
            throw new IllegalStateException("积分账户与流水写入失败");
        }
        return after;
    }
}
