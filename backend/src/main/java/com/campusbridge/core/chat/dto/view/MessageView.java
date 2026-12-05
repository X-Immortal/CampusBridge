package com.campusbridge.core.chat.dto.view;

import io.swagger.v3.oas.annotations.media.Schema;
import com.campusbridge.core.chat.entity.Message;
import com.campusbridge.core.chat.enums.MessageType;
import com.campusbridge.core.common.enums.ContentItemType;
import java.time.LocalDateTime;

@Schema(description = "已保存的私聊消息")
public record MessageView(Long id, Long conversationId, Long senderId, MessageType type,
                          String content, Long fileId, ContentItemType contextType, Long contextId,
                          LocalDateTime createdAt, String imageUrl) {
    public static MessageView from(Message message) {
        String imageUrl = message.getFileId() == null ? null
                : "/api/v1/conversations/" + message.getConversationId() + "/messages/" + message.getId() + "/image";
        return new MessageView(message.getId(), message.getConversationId(), message.getSenderId(), message.getType(),
                message.getContent(), message.getFileId(), message.getContextType(), message.getContextId(),
                message.getCreatedAt(), imageUrl);
    }
}
