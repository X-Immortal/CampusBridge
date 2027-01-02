package com.campusbridge.chat.dto.view;

import com.campusbridge.common.web.ApiPaths;
import java.time.LocalDateTime;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

public record ConversationView(UUID id, UUID peerUserId, @Nullable String peerNickname,
                               @Nullable String peerAvatarUrl, long lastSequence,
                               @Nullable LocalDateTime lastMessageAt, @Nullable String lastMessagePreview,
                               Integer unreadCount, long lastReadSequence, @Nullable LocalDateTime lastReadAt,
                               LocalDateTime createdAt) {

    public record Row(UUID id, UUID peerUserId, @Nullable String peerNickname, @Nullable UUID avatarFileId,
                      long lastSequence, @Nullable LocalDateTime lastMessageAt,
                      @Nullable String lastMessagePreview, Integer unreadCount, long lastReadSequence,
                      @Nullable LocalDateTime lastReadAt, LocalDateTime createdAt) {
        public ConversationView toView(ApiPaths apiPaths) {
            return new ConversationView(id, peerUserId, peerNickname, apiPaths.avatar(peerUserId, avatarFileId),
                    lastSequence, lastMessageAt, lastMessagePreview, unreadCount, lastReadSequence, lastReadAt,
                    createdAt);
        }
    }
}
