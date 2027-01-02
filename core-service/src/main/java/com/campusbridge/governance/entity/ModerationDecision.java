package com.campusbridge.governance.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.campusbridge.common.spi.ReportTarget;
import com.campusbridge.governance.enums.DecisionAction;
import com.campusbridge.governance.enums.Severity;
import java.time.LocalDateTime;
import java.util.UUID;
import lombok.Data;

@Data
@TableName("moderation_decisions")
public class ModerationDecision {
    @TableId(type = IdType.INPUT) private UUID id;
    private ReportTarget targetType;
    private UUID targetId;
    private UUID handlerId;
    private DecisionAction action;
    private Severity severity;
    private UUID targetUserId;
    private Boolean accountDisabled;
    private String decisionNote;
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime handledAt;
}
