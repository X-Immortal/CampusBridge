package com.campusbridge.core.governance.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;
import lombok.Data;
import com.campusbridge.core.common.spi.ReportTarget;
import com.campusbridge.core.governance.enums.DecisionAction;
import com.campusbridge.core.governance.enums.Severity;

@Data
@TableName("moderation_decisions")
public class ModerationDecision {
    @TableId(type = IdType.AUTO) private Long id;
    private ReportTarget targetType;
    private Long targetId;
    private Long handlerId;
    private DecisionAction action;
    private Severity severity;
    private Integer creditDeducted;
    private Long targetUserId;
    private Boolean accountDisabled;
    private String decisionNote;
    private LocalDateTime handledAt;
}
