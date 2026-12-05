package com.campusbridge.core.payment.service;

import com.campusbridge.core.common.BusinessException;
import com.campusbridge.core.common.ErrorCode;
import com.campusbridge.core.payment.channel.PaymentChannel;
import com.campusbridge.core.payment.entity.PaymentOrder;
import com.campusbridge.core.payment.mapper.PaymentMapper;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class EscrowService {
    private final PaymentMapper mapper;
    private final Map<PaymentOrder.Channel, PaymentChannel> channels;

    public EscrowService(PaymentMapper mapper, List<PaymentChannel> channels) {
        this.mapper = mapper;
        this.channels = channels.stream().collect(Collectors.toUnmodifiableMap(
                PaymentChannel::channel, Function.identity()));
    }

    public void freeze(long taskId, long payerId, int amount) {
        if (amount <= 0) {
            throw new BusinessException(ErrorCode.COMMON_001_VALIDATION_ERROR, "托管积分必须为正数");
        }
        try {
            if (mapper.insertOrder(UUID.randomUUID().toString(), taskId, payerId, amount) != 1) {
                throw new IllegalStateException("创建托管支付单失败");
            }
        } catch (DuplicateKeyException duplicate) {
            throw new BusinessException(ErrorCode.COMMON_003_CONFLICT, "任务已有托管支付单");
        }
        PaymentOrder order = frozen(taskId);
        channels.get(order.channel()).freeze(order);
    }

    public void settle(long taskId, long payeeId) {
        PaymentOrder order = frozen(taskId);
        if (order.payerId() == payeeId || mapper.settle(order.id(), payeeId) != 1) {
            throw new BusinessException(ErrorCode.COMMON_003_CONFLICT, "无法结算该支付单");
        }
        channels.get(order.channel()).settle(order, payeeId);
    }

    public void refund(long taskId) {
        PaymentOrder order = frozen(taskId);
        if (mapper.refund(order.id()) != 1) {
            throw new BusinessException(ErrorCode.COMMON_003_CONFLICT, "无法退回该支付单");
        }
        channels.get(order.channel()).refund(order);
    }

    private PaymentOrder frozen(long taskId) {
        PaymentOrder order = mapper.lockOrder(taskId);
        if (order == null || order.status() != PaymentOrder.State.FROZEN) {
            throw new BusinessException(ErrorCode.COMMON_003_CONFLICT, "任务没有待结算的托管积分");
        }
        return order;
    }
}
