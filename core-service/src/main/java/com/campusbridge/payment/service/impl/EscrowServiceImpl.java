package com.campusbridge.payment.service.impl;

import com.campusbridge.payment.service.EscrowService;
import com.campusbridge.common.error.BusinessException;
import com.campusbridge.common.error.ErrorCode;
import com.campusbridge.payment.channel.PaymentChannel;
import com.campusbridge.payment.entity.PaymentOrder;
import com.campusbridge.payment.enums.EscrowStatus;
import com.campusbridge.payment.mapper.PaymentOrderMapper;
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
    @Transactional(readOnly = true)
    public EscrowStatus status(UUID taskId) {
        return mapper.escrowStatus(taskId);
    }

    @Override
    public void freeze(UUID taskId, UUID payerId, int amountYuan) {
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
        initial.setStatus(EscrowStatus.FROZEN);
        try {
            if (mapper.insert(initial) != 1) {
                throw new IllegalStateException("创建托管支付单失败");
            }
        } catch (DuplicateKeyException duplicate) {
            throw new BusinessException(ErrorCode.RESOURCE_CONFLICT, "任务已有托管支付单");
        }
        channel(initial.getChannel()).freeze(initial);
    }

    @Override
    public void settle(UUID taskId, UUID payeeId) {
        PaymentOrder order = frozen(taskId);
        if (order.getPayerId().equals(payeeId) || mapper.settle(order.getId(), payeeId) != 1) {
            throw new BusinessException(ErrorCode.RESOURCE_CONFLICT, "无法结算该支付单");
        }
        channel(order.getChannel()).settle(order, payeeId);
    }

    @Override
    public void refund(UUID taskId) {
        PaymentOrder order = frozen(taskId);
        if (mapper.refund(order.getId()) != 1) {
            throw new BusinessException(ErrorCode.RESOURCE_CONFLICT, "无法退回该支付单");
        }
        channel(order.getChannel()).refund(order);
    }

    /** 渠道未启用或已下线时给出业务错误，而不是在空引用上崩掉。 */
    private PaymentChannel channel(PaymentOrder.Channel channel) {
        PaymentChannel target = channel == null ? null : channels.get(channel);
        if (target == null) {
            throw new BusinessException(ErrorCode.SERVICE_UNAVAILABLE, "该支付渠道暂不可用");
        }
        return target;
    }

    private PaymentOrder frozen(UUID taskId) {
        PaymentOrder order = mapper.lockTaskOrder(taskId);
        if (order == null || order.getStatus() != EscrowStatus.FROZEN) {
            throw new BusinessException(ErrorCode.RESOURCE_CONFLICT, "任务没有处于冻结状态的托管支付单");
        }
        return order;
    }
}
