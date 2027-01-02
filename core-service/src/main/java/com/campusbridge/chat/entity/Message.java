package com.campusbridge.chat.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.extension.handlers.JacksonTypeHandler;
import com.campusbridge.chat.dto.MessagePart;
import com.campusbridge.chat.enums.MessageType;
import java.time.LocalDateTime;
import java.util.List;
import lombok.Data;

@Data
@TableName(value = "messages", autoResultMap = true)
public class Message {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long conversationId;
    private Long senderId;
    private MessageType type;
    @TableField(typeHandler = JacksonTypeHandler.class)
    private List<MessagePart> content;
    private String preview;
    private Long fileId;
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createdAt;
}
