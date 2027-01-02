package com.campusbridge.chat.dto.view;

import com.campusbridge.chat.dto.MessagePart;
import com.campusbridge.chat.entity.Message;
import com.campusbridge.common.web.ApiPaths;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Schema(description = "已保存的私聊消息")
public record MessageView(UUID id, UUID conversationId, long sequence, UUID senderId, List<MessagePart> content,
                          LocalDateTime createdAt) {
    public static MessageView from(Message message, ApiPaths paths) {
        var content = message.getContent().stream().map(part -> part instanceof MessagePart.Image image
                ? new MessagePart.Image(image.fileId(), paths.messageImage(
                        message.getConversationId(), message.getId(), image.fileId()))
                : part).toList();
        return new MessageView(message.getId(), message.getConversationId(), message.getMessageSequence(),
                message.getSenderId(), content, message.getCreatedAt());
    }
}
