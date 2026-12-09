package com.campusbridge.chat.dto.view;

import io.swagger.v3.oas.annotations.media.Schema;
import com.campusbridge.chat.entity.Message;
import com.campusbridge.chat.enums.MessageType;
import com.campusbridge.common.web.ApiPaths;
import com.campusbridge.chat.enums.MessageContextType;
import java.time.LocalDateTime;

@Schema(description = "已保存的私聊消息")
public record MessageView(Long id, Long conversationId, Long senderId, MessageType type,
                          String content, Long fileId, MessageContextType contextType, Long contextId,
                          LocalDateTime createdAt, String imageUrl) {
    public static MessageView from(Message message, ApiPaths apiPaths) {
        String imageUrl = message.getFileId() == null ? null
                : apiPaths.messageImage(message.getConversationId(), message.getId());
        return new MessageView(message.getId(), message.getConversationId(), message.getSenderId(), message.getType(),
                message.getContent(), message.getFileId(), message.getContextType(), message.getContextId(),
                message.getCreatedAt(), imageUrl);
    }
}
