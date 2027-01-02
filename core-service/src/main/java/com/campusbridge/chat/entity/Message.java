package com.campusbridge.chat.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.extension.handlers.JacksonTypeHandler;
import com.campusbridge.chat.dto.MessagePart;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import lombok.Data;

@Data
@TableName(value = "messages", autoResultMap = true)
public class Message {
    @TableId(type = IdType.INPUT)
    private UUID id;
    private UUID conversationId;
    private long messageSequence;
    private UUID senderId;
    @TableField(typeHandler = JacksonTypeHandler.class)
    private List<MessagePart> content;
    private String preview;
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createdAt;
}
