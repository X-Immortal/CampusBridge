package com.campusbridge.core.payment.entity;

import com.campusbridge.core.payment.enums.PointBizType;
import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@TableName("point_transactions")
public class PointTransaction {
    @TableId(type = IdType.AUTO)
    private Long id;
    private long userId;
    private Long paymentOrderId;
    private Type type;
    private int balanceDelta;
    private int frozenDelta;
    private int balanceAfter;
    private int frozenAfter;
    private PointBizType bizType;
    private Long bizId;
    private String remark;
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createdAt;

    public enum Type { INITIAL_VERIFICATION, DAILY_CHECK_IN, ESCROW_FREEZE, ESCROW_SETTLE, ESCROW_REFUND }
}
