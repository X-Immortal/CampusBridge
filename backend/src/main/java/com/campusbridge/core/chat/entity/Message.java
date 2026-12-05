package com.campusbridge.core.chat.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.campusbridge.core.common.enums.ContentItemType;
import com.campusbridge.core.chat.enums.MessageType;
import lombok.Data;
import java.time.LocalDateTime;

@Data
@TableName("messages")
public class Message {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long conversationId;
    private Long senderId;
    private MessageType type;
    private String content;
    private Long fileId;
    private ContentItemType contextType;
    private Long contextId;
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createdAt;
}
