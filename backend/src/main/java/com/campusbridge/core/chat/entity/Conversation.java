package com.campusbridge.core.chat.entity;

import lombok.Data;
import java.time.LocalDateTime;

@Data
public class Conversation {
    private Long id;
    private Long userAId;
    private Long userBId;
    private Long lastMessageId;
    private LocalDateTime lastMessageAt;
    private LocalDateTime createdAt;

    public long peer(long userId) {
        return userAId == userId ? userBId : userAId;
    }
}
