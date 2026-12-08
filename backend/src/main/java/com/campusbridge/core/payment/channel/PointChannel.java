package com.campusbridge.core.payment.channel;

import com.campusbridge.core.payment.enums.PointBizType;
import com.campusbridge.core.common.BusinessException;
import com.campusbridge.core.common.ErrorCode;
import com.campusbridge.core.payment.entity.PaymentOrder;
import com.campusbridge.core.payment.entity.PointAccount;
import com.campusbridge.core.payment.entity.PointTransaction.Type;
import com.campusbridge.core.payment.entity.PointTransaction;
import com.campusbridge.core.payment.mapper.PointAccountMapper;
import com.campusbridge.core.payment.mapper.PointTransactionMapper;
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
                PointBizType.TASK, order.getBizId(), "发布任务冻结积分");
    }

    @Override
    public void refund(PaymentOrder order) {
        int points = toPoints(order);
        change(lock(order.getPayerId()), points, -points, Type.ESCROW_REFUND, order.getId(),
                PointBizType.TASK, order.getBizId(), "托管积分退回发布者");
    }

    @Override
    public void settle(PaymentOrder order, long payeeId) {
        int points = toPoints(order);
        long payerId = order.getPayerId();
        PointAccount first = lock(Math.min(payerId, payeeId));
        PointAccount second = lock(Math.max(payerId, payeeId));
        change(first.userId() == payerId ? first : second, 0, -points, Type.ESCROW_SETTLE,
                order.getId(), PointBizType.TASK, order.getBizId(), "托管积分划出");
        change(first.userId() == payeeId ? first : second, points, 0, Type.ESCROW_SETTLE,
                order.getId(), PointBizType.TASK, order.getBizId(), "履约积分到账");
    }

    private int toPoints(PaymentOrder order) {
        return Math.multiplyExact(order.getAmount(), POINTS_PER_YUAN);
    }

    public PointAccount lock(long userId) {
        PointAccount account = accounts.lockAccount(userId);
        if (account == null) {
            throw new BusinessException(ErrorCode.RESOURCE_CONFLICT, "积分账户不存在");
        }
        return account;
    }

    public PointAccount change(PointAccount before, int delta, int frozenDelta, Type type, Long orderId,
                               PointBizType bizType, Long bizId, String remark) {
        PointAccount after = new PointAccount(before.userId(), Math.addExact(before.balance(), delta),
                Math.addExact(before.frozenBalance(), frozenDelta));
        if (after.balance() < 0 || after.frozenBalance() < 0) {
            throw new BusinessException(ErrorCode.INSUFFICIENT_POINTS);
        }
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
