package com.campusbridge.core.chat.dto.view;

import java.time.LocalDateTime;

public record ConversationView(Long id, Long peerUserId, String peerNickname, Long lastMessageId,
                               LocalDateTime lastMessageAt, String lastMessagePreview, Integer unreadCount,
                               Long lastReadMessageId, LocalDateTime lastReadAt, LocalDateTime createdAt) {
}
