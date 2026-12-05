package com.campusbridge.core.payment.channel;

import com.campusbridge.core.common.BusinessException;
import com.campusbridge.core.common.ErrorCode;
import com.campusbridge.core.payment.entity.PaymentOrder;
import com.campusbridge.core.payment.entity.PointAccount;
import com.campusbridge.core.payment.entity.PointTransaction.Type;
import com.campusbridge.core.payment.mapper.PaymentMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class PointChannel implements PaymentChannel {
    private final PaymentMapper mapper;

    @Override
    public PaymentOrder.Channel channel() {
        return PaymentOrder.Channel.POINT;
    }

    @Override
    public void freeze(PaymentOrder order) {
        change(lock(order.payerId()), -order.amount(), order.amount(), Type.ESCROW_FREEZE, order.id(),
                "TASK", order.taskId(), "发布任务冻结积分");
    }

    @Override
    public void refund(PaymentOrder order) {
        change(lock(order.payerId()), order.amount(), -order.amount(), Type.ESCROW_REFUND, order.id(),
                "TASK", order.taskId(), "托管积分退回发布者");
    }

    @Override
    public void settle(PaymentOrder order, long payeeId) {
        long payerId = order.payerId();
        PointAccount first = lock(Math.min(payerId, payeeId));
        PointAccount second = lock(Math.max(payerId, payeeId));
        change(first.userId() == payerId ? first : second, 0, -order.amount(), Type.ESCROW_SETTLE,
                order.id(), "TASK", order.taskId(), "托管积分划出");
        change(first.userId() == payeeId ? first : second, order.amount(), 0, Type.ESCROW_SETTLE,
                order.id(), "TASK", order.taskId(), "履约积分到账");
    }

    public PointAccount lock(long userId) {
        PointAccount account = mapper.lockAccount(userId);
        if (account == null) {
            throw new BusinessException(ErrorCode.COMMON_003_CONFLICT, "积分账户不存在");
        }
        return account;
    }

    public PointAccount change(PointAccount before, int delta, int frozenDelta, Type type, Long orderId,
                               String bizType, Long bizId, String remark) {
        PointAccount after = new PointAccount(before.userId(), Math.addExact(before.balance(), delta),
                Math.addExact(before.frozenBalance(), frozenDelta));
        if (after.balance() < 0 || after.frozenBalance() < 0) {
            throw new BusinessException(ErrorCode.COMMON_003_CONFLICT, "可用或冻结积分不足");
        }
        if (mapper.updateAccount(after) != 1
                || mapper.record(after, orderId, type, delta, frozenDelta, bizType, bizId, remark) != 1) {
            throw new IllegalStateException("积分账户与流水写入失败");
        }
        return after;
    }
}
