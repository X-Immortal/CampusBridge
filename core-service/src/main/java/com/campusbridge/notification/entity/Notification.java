package com.campusbridge.notification.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.campusbridge.common.enums.NotificationType;
import com.campusbridge.common.spi.RelatedType;
import java.time.LocalDateTime;
import lombok.Data;

@Data
@TableName("notifications")
public class Notification {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long receiverId;
    private NotificationType type;
    private String title;
    private String content;
    private RelatedType relatedType;
    private Long relatedId;
    private Long actorId;
    private Long replyId;
    private Long negotiationId;
    private Long applicationId;
    private Long proofId;
    private LocalDateTime readAt;
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createdAt;
}
