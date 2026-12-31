package com.campusbridge.chat.dto.view;

import com.campusbridge.common.web.ApiPaths;
import java.time.LocalDateTime;
import org.jspecify.annotations.Nullable;

public record ConversationView(Long id, Long peerUserId, @Nullable String peerNickname,
                               @Nullable String peerAvatarUrl, @Nullable Long lastMessageId,
                               @Nullable LocalDateTime lastMessageAt, @Nullable String lastMessagePreview,
                               Integer unreadCount, Long lastReadMessageId, @Nullable LocalDateTime lastReadAt,
                               LocalDateTime createdAt) {

    public record Row(Long id, Long peerUserId, @Nullable String peerNickname, @Nullable Long avatarFileId,
                      @Nullable Long lastMessageId, @Nullable LocalDateTime lastMessageAt,
                      @Nullable String lastMessagePreview, Integer unreadCount, Long lastReadMessageId,
                      @Nullable LocalDateTime lastReadAt, LocalDateTime createdAt) {
        public ConversationView toView(ApiPaths apiPaths) {
            return new ConversationView(id, peerUserId, peerNickname, apiPaths.avatar(peerUserId, avatarFileId),
                    lastMessageId, lastMessageAt, lastMessagePreview, unreadCount, lastReadMessageId, lastReadAt,
                    createdAt);
        }
    }
}
