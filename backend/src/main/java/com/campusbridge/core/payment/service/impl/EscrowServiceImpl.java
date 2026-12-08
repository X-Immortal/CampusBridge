package com.campusbridge.core.payment.service.impl;

import com.campusbridge.core.payment.service.EscrowService;

import com.campusbridge.core.common.BusinessException;
import com.campusbridge.core.common.ErrorCode;
import com.campusbridge.core.payment.channel.PaymentChannel;
import com.campusbridge.core.payment.entity.PaymentOrder;
import com.campusbridge.core.payment.mapper.PaymentOrderMapper;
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
public class EscrowServiceImpl implements EscrowService {
    private final PaymentOrderMapper mapper;
    private final Map<PaymentOrder.Channel, PaymentChannel> channels;

    public EscrowServiceImpl(PaymentOrderMapper mapper, List<PaymentChannel> channels) {
        this.mapper = mapper;
        this.channels = channels.stream().collect(Collectors.toUnmodifiableMap(
                PaymentChannel::channel, Function.identity()));
    }

    @Override
    public void freeze(long taskId, long payerId, int amountYuan) {
        if (amountYuan <= 0) {
            throw new BusinessException(ErrorCode.INVALID_REQUEST, "托管金额须为正整数元");
        }
        var initial = new PaymentOrder();
        initial.setOrderNo(UUID.randomUUID().toString());
        initial.setBizType(PaymentOrder.BizType.TASK_ESCROW);
        initial.setBizId(taskId);
        initial.setPayerId(payerId);
        initial.setAmount(amountYuan);
        initial.setChannel(PaymentOrder.Channel.POINT);
        initial.setStatus(PaymentOrder.State.FROZEN);
        try {
            if (mapper.insert(initial) != 1) {
                throw new IllegalStateException("创建托管支付单失败");
            }
        } catch (DuplicateKeyException duplicate) {
            throw new BusinessException(ErrorCode.RESOURCE_CONFLICT, "任务已有托管支付单");
        }
        channels.get(initial.getChannel()).freeze(initial);
    }

    @Override
    public void settle(long taskId, long payeeId) {
        PaymentOrder order = frozen(taskId);
        if (order.getPayerId() == payeeId || mapper.settle(order.getId(), payeeId) != 1) {
            throw new BusinessException(ErrorCode.RESOURCE_CONFLICT, "无法结算该支付单");
        }
        channels.get(order.getChannel()).settle(order, payeeId);
    }

    @Override
    public void refund(long taskId) {
        PaymentOrder order = frozen(taskId);
        if (mapper.refund(order.getId()) != 1) {
            throw new BusinessException(ErrorCode.RESOURCE_CONFLICT, "无法退回该支付单");
        }
        channels.get(order.getChannel()).refund(order);
    }

    private PaymentOrder frozen(long taskId) {
        PaymentOrder order = mapper.lockTaskOrder(taskId);
        if (order == null || order.getStatus() != PaymentOrder.State.FROZEN) {
            throw new BusinessException(ErrorCode.RESOURCE_CONFLICT, "任务没有处于冻结状态的托管支付单");
        }
        return order;
    }
}
