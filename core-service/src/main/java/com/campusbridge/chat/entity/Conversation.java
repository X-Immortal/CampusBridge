package com.campusbridge.chat.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.util.UUID;
import lombok.Data;
import java.time.LocalDateTime;

@Data
@TableName("conversations")
public class Conversation {
    @TableId(type = IdType.INPUT)
    private UUID id;
    private UUID userAId;
    private UUID userBId;
    private long lastSequence;
    private LocalDateTime lastMessageAt;
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createdAt;

    public UUID peer(UUID userId) {
        return userAId.equals(userId) ? userBId : userAId;
    }
}
