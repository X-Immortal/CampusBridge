package com.campusbridge.core.chat.dto.view;

import java.time.LocalDateTime;
import lombok.Data;

@Data
public class ConversationView {
    private Long id;
    private Long peerUserId;
    private String peerNickname;
    private Long lastMessageId;
    private LocalDateTime lastMessageAt;
    private String lastMessagePreview;
    private Integer unreadCount;
    private Long lastReadMessageId;
    private LocalDateTime lastReadAt;
    private LocalDateTime createdAt;
}
