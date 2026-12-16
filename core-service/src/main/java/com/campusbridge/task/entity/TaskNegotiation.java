package com.campusbridge.task.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.campusbridge.task.enums.NegotiationExpiry;
import com.campusbridge.task.enums.NegotiationStatus;
import java.time.LocalDateTime;
import lombok.Data;

@Data
@TableName("task_negotiations")
public class TaskNegotiation {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long taskId;
    private Long initiatorId;
    private String reason;
    private LocalDateTime createdAt;
    private LocalDateTime expiresAt;
    private NegotiationStatus status;
    private Long handlerId;
    private LocalDateTime handledAt;
    private String rejectionReason;
    private NegotiationExpiry expiryReason;

    public boolean expiredAt(LocalDateTime now) {
        return status == NegotiationStatus.PENDING && !expiresAt.isAfter(now);
    }
}
