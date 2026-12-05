package com.campusbridge.core.task.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.campusbridge.core.task.enums.DisputeRuling;
import com.campusbridge.core.task.enums.DisputeStatus;
import com.campusbridge.core.task.enums.FulfillmentRole;
import java.time.LocalDateTime;
import lombok.Data;

@Data
@TableName("task_disputes")
public class TaskDispute {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long taskId;
    private Long fulfillmentId;
    private Long initiatorId;
    private FulfillmentRole initiatorRole;
    private String reason;
    private DisputeStatus status;
    private DisputeRuling ruling;
    private String rulingNote;
    private Long handlerId;
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createdAt;
    private LocalDateTime handledAt;
}
