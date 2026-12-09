package com.campusbridge.core.chat.dto.view;

import com.campusbridge.core.common.ApiPaths;
import java.time.LocalDateTime;

public record ConversationView(Long id, Long peerUserId, String peerNickname, String peerAvatarUrl,
                               Long lastMessageId, LocalDateTime lastMessageAt, String lastMessagePreview,
                               Integer unreadCount,
                               Long lastReadMessageId, LocalDateTime lastReadAt, LocalDateTime createdAt) {

    public record Row(Long id, Long peerUserId, String peerNickname, Long avatarFileId,
                      Long lastMessageId, LocalDateTime lastMessageAt, String lastMessagePreview, Integer unreadCount,
                      Long lastReadMessageId, LocalDateTime lastReadAt, LocalDateTime createdAt) {
        public ConversationView toView(ApiPaths apiPaths) {
            return new ConversationView(id, peerUserId, peerNickname, apiPaths.avatar(peerUserId, avatarFileId),
                    lastMessageId, lastMessageAt, lastMessagePreview, unreadCount, lastReadMessageId, lastReadAt,
                    createdAt);
        }
    }
}
