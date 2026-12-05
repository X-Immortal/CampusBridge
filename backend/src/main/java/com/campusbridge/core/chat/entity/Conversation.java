package com.campusbridge.core.chat.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.TableField;
import lombok.Data;
import java.time.LocalDateTime;

@Data
public class Conversation {
    private Long id;
    private Long userAId;
    private Long userBId;
    private Long lastMessageId;
    private LocalDateTime lastMessageAt;
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createdAt;

    public long peer(long userId) {
        return userAId == userId ? userBId : userAId;
    }
}
