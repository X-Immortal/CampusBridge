package com.campusbridge.task.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.campusbridge.task.enums.NegotiationExpiry;
import com.campusbridge.task.enums.NegotiationStatus;
import java.time.LocalDateTime;
import java.util.UUID;
import lombok.Data;

@Data
@TableName("task_negotiations")
public class TaskNegotiation {
    @TableId(type = IdType.INPUT)
    private UUID id;
    private UUID taskId;
    private UUID initiatorId;
    private String reason;
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createdAt;
    private LocalDateTime expiresAt;
    private NegotiationStatus status;
    private UUID handlerId;
    private LocalDateTime handledAt;
    private String rejectionReason;
    private NegotiationExpiry expiryReason;

    public boolean expiredAt(LocalDateTime now) {
        return status == NegotiationStatus.PENDING && !expiresAt.isAfter(now);
    }
}
