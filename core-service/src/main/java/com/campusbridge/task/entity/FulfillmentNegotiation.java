package com.campusbridge.task.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.campusbridge.task.enums.NegotiationExpiry;
import com.campusbridge.task.enums.NegotiationKind;
import com.campusbridge.task.enums.NegotiationStatus;
import java.time.LocalDateTime;
import lombok.Data;

@Data
@TableName("fulfillment_negotiations")
public class FulfillmentNegotiation {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long fulfillmentId;
    private NegotiationKind kind;
    private Long initiatorId;
    private String reason;
    private LocalDateTime originalDeadline;
    private LocalDateTime proposedDeadline;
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
