package com.campusbridge.core.task.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.campusbridge.core.task.enums.FulfillmentStatus;
import java.time.LocalDateTime;
import lombok.Data;

@Data
@TableName("task_fulfillments")
public class TaskFulfillment {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long taskId;
    private Long requesterId;
    private Long providerId;
    @TableField(exist = false)
    private String requesterName;
    @TableField(exist = false)
    private String providerName;
    private FulfillmentStatus status;
    private String withdrawReason;
    private LocalDateTime acceptedAt;
    private LocalDateTime submittedAt;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private LocalDateTime confirmationTimeoutRemindedAt;
    private LocalDateTime completedAt;
    private LocalDateTime closedAt;
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updatedAt;
}
