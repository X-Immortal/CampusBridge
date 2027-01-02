package com.campusbridge.chat.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.campusbridge.chat.enums.MessageContextType;
import com.campusbridge.chat.enums.MessageType;
import java.util.UUID;
import lombok.Data;
import java.time.LocalDateTime;

@Data
@TableName("messages")
public class Message {
    @TableId(type = IdType.INPUT)
    private UUID id;
    private UUID conversationId;
    private long messageSequence;
    private UUID senderId;
    private MessageType type;
    private String content;
    private UUID fileId;
    private MessageContextType contextType;
    private UUID contextId;
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createdAt;
}
