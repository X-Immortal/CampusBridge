package com.campusbridge.task.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.campusbridge.task.enums.DisputeRuling;
import com.campusbridge.task.enums.DisputeStatus;
import com.campusbridge.task.enums.TaskRole;
import java.time.LocalDateTime;
import java.util.UUID;
import lombok.Data;

@Data
@TableName("task_disputes")
public class TaskDispute {
    @TableId(type = IdType.INPUT)
    private UUID id;
    private UUID taskId;
    private UUID initiatorId;
    private TaskRole initiatorRole;
    private String reason;
    private DisputeStatus status;
    private DisputeRuling ruling;
    private String rulingNote;
    private UUID handlerId;
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createdAt;
    private LocalDateTime handledAt;
}
