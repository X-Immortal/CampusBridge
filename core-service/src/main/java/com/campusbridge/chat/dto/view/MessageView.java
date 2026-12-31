package com.campusbridge.chat.dto.view;

import com.campusbridge.chat.entity.Message;
import com.campusbridge.chat.enums.MessageContextType;
import com.campusbridge.chat.enums.MessageType;
import com.campusbridge.common.web.ApiPaths;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDateTime;
import org.jspecify.annotations.Nullable;

@Schema(description = "已保存的私聊消息")
public record MessageView(Long id, Long conversationId, Long senderId, MessageType type, String content,
                          @Nullable Long fileId, @Schema(enumAsRef = true) @Nullable MessageContextType contextType,
                          @Nullable Long contextId, LocalDateTime createdAt, @Nullable String imageUrl) {
    public static MessageView from(Message message, ApiPaths apiPaths) {
        String imageUrl = message.getFileId() == null ? null
                : apiPaths.messageImage(message.getConversationId(), message.getId());
        return new MessageView(message.getId(), message.getConversationId(), message.getSenderId(), message.getType(),
                message.getContent(), message.getFileId(), message.getContextType(), message.getContextId(),
                message.getCreatedAt(), imageUrl);
    }
}
