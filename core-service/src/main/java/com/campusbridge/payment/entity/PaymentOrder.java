package com.campusbridge.payment.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.campusbridge.payment.enums.EscrowStatus;
import java.time.LocalDateTime;
import java.util.UUID;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@TableName("payment_orders")
public class PaymentOrder {
    @TableId(type = IdType.INPUT)
    private UUID id;
    private String orderNo;
    private BizType bizType;
    private UUID bizId;
    private UUID payerId;
    private UUID payeeId;
    private int amount;
    private EscrowStatus status;
    private Channel channel;
    private LocalDateTime settledAt;
    private LocalDateTime refundedAt;
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createdAt;
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updatedAt;

    public enum BizType { TASK_ESCROW }
    public enum Channel { POINT }
}
