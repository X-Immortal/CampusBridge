package com.campusbridge.notification.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.campusbridge.common.enums.NotificationType;
import com.campusbridge.common.spi.RelatedType;
import java.time.LocalDateTime;
import java.util.UUID;
import lombok.Data;

@Data
@TableName("notifications")
public class Notification {
    @TableId(type = IdType.INPUT)
    private UUID id;
    private UUID receiverId;
    private NotificationType type;
    private String title;
    private String content;
    private RelatedType relatedType;
    private UUID relatedId;
    private UUID actorId;
    private UUID replyId;
    private UUID negotiationId;
    private UUID applicationId;
    private UUID proofId;
    private LocalDateTime readAt;
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createdAt;
}
