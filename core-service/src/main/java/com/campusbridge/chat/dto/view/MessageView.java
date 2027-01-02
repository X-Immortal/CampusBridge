package com.campusbridge.chat.dto.view;

import com.campusbridge.chat.dto.MessagePart;
import com.campusbridge.chat.entity.Message;
import io.swagger.v3.oas.annotations.media.Schema;
import com.campusbridge.common.web.ApiPaths;
import java.time.LocalDateTime;
import java.util.List;

@Schema(description = "已保存的私聊消息")
public record MessageView(Long id, Long conversationId, Long senderId, List<MessagePart> content,
                          LocalDateTime createdAt) {
    public static MessageView from(Message message, ApiPaths paths) {
        var content = message.getContent().stream().map(part -> part instanceof MessagePart.Image image
                ? new MessagePart.Image(image.fileId(), paths.messageImage(
                        message.getConversationId(), message.getId(), image.fileId()))
                : part).toList();
        return new MessageView(message.getId(), message.getConversationId(), message.getSenderId(),
                content, message.getCreatedAt());
    }
}
