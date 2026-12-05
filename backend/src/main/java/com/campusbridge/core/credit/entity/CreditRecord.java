package com.campusbridge.core.credit.entity;

import com.campusbridge.core.credit.enums.CreditSourceType;
import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.campusbridge.core.credit.enums.CreditEvent;
import java.time.LocalDateTime;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@TableName("credit_records")
public class CreditRecord {
    @TableId(type = IdType.AUTO)
    private Long id;
    private long userId;
    private Long counterpartyId;
    private CreditEvent eventType;
    private int changeValue;
    private int scoreAfter;
    private String reason;
    private CreditSourceType sourceType;
    private long sourceId;
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createdAt;
}
